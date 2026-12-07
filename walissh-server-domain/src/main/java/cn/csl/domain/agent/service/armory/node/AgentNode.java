package cn.csl.domain.agent.service.armory.node;

import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.model.valobj.enums.RagMode;
import cn.csl.domain.agent.service.armory.AbstractArmorySupport;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import cn.csl.domain.agent.service.armory.matter.mcp.client.IToolMcpCreateService;
import cn.csl.domain.agent.service.armory.matter.mcp.client.factory.DefaultMcpClientFactory;
import cn.csl.domain.agent.service.armory.matter.patch.IgnoredParameterToolCallback;
import cn.csl.domain.agent.service.armory.matter.patch.SpringAiLlm;
import cn.csl.domain.agent.service.armory.matter.patch.SpringAiTool;
import cn.csl.domain.agent.service.armory.matter.rag.RagBeforeModelCallback;
import cn.csl.domain.agent.service.armory.matter.rag.RagCallbackFactory;
import cn.csl.domain.agent.service.armory.matter.rag.RagSupplementToolFactory;
import cn.csl.domain.agent.service.armory.matter.rag.RagToolFactory;
import cn.csl.domain.agent.service.armory.matter.skill.IToolSkillsCreateService;
import cn.csl.types.exception.AgentException;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.google.adk.agents.LlmAgent;
import com.google.adk.tools.BaseTool;
import com.google.adk.tools.FunctionTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springaicommunity.agent.common.task.subagent.SubagentReference;
import org.springaicommunity.agent.common.task.subagent.SubagentType;
import org.springaicommunity.agent.common.workspace.Workspace;
import org.springaicommunity.agent.exec.LocalExecBackend;
import org.springaicommunity.agent.tools.*;
import org.springaicommunity.agent.tools.task.TaskOutputTool;
import org.springaicommunity.agent.tools.task.TaskTool;
import org.springaicommunity.agent.tools.task.claude.ClaudeSubagentDefinition;
import org.springaicommunity.agent.tools.task.claude.ClaudeSubagentExecutor;
import org.springaicommunity.agent.tools.task.claude.ClaudeSubagentResolver;
import org.springaicommunity.agent.tools.task.repository.DefaultTaskRepository;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * @Author 陈世流
 * @Date 2026/11/27 16:10
 * @Description: 智能体装配节点
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AgentNode extends AbstractArmorySupport {

    /**
     * AutoMemory 系统提示词只加载一次
     */
    private static volatile String MEMORY_SYSTEM_PROMPT;

    private final AgentWorkflowNode agentWorkflowNode;
    private final DefaultMcpClientFactory defaultMcpClientFactory;
    private final IToolSkillsCreateService toolSkillsCreateService;
    private final RagToolFactory ragToolFactory;
    private final RagCallbackFactory ragCallbackFactory;
    private final RagSupplementToolFactory ragSupplementToolFactory;

    /**
     * 业务流程受理(模板方法,子类必实现)。
     *
     * <p>节点核心业务:处理自身业务逻辑(可读取 {@link com.csl.wrench3.design.framework.tree.Context} 中异步加载的数据),
     * 若存在下层分支,通过调用 {@link #router} 将流程递归转交给子节点,
     * 并将子节点结果作为本节点结果向上返回;叶子节点直接返回业务结果,不再递归。</p>
     *
     * @param requestParameter 入参
     * @param dynamicContext   上下文
     * @return 本节点(或其子树)业务处理结果
     * @throws Exception 业务处理异常
     */
    @Override
    protected AiAgentRegisterVO doApply(ArmoryCommandEntity requestParameter, DefaultArmoryFactory.DynamicContext dynamicContext) throws Exception {
        log.info("Ai Agent 装配操作 - AgentNode (sessionScoped={})", dynamicContext.isSessionScoped());
        ChatModel chatModel = dynamicContext.getChatModel();

        AiAgentConfigTableVO aiAgentConfigTableVO = requestParameter.getAiAgentConfigTableVO();
        List<AiAgentConfigTableVO.Module.Agent> agentList = aiAgentConfigTableVO.getModule().getAgents();
        String agentId = aiAgentConfigTableVO.getAgent().getAgentId();

        // 按配置构建工具（共享 MCP/skills + 当前作用域的本地工具），并适配成 ADK BaseTool
        AiAgentConfigTableVO.Module.ChatModel chatModelConfig = aiAgentConfigTableVO.getModule().getChatModel();
        AiAgentConfigTableVO.Module.ChatModel.Rag rag = chatModelConfig.getRag();
        validateRag(rag);

        // RAG 装配：
        // - mode=TOOL：只注册检索工具，由模型决定是否调用；
        // - mode=ALWAYS：只挂预检索回调，不注册工具；
        // - mode=HYBRID：挂预检索回调，同时注册受控的补充检索工具。
        RagBeforeModelCallback ragCallback = (isRagAlwaysMode(rag) || isRagHybridMode(rag))
                ? ragCallbackFactory.create(rag)
                : null;

        // AutoMemory 需要配套系统提示词，明确记忆文件的读写约定；
        // 提示词里的 {MEMORIES_ROOT_DIERCTORY} 必须替换，否则会被 ADK 当成会话状态变量解析而报错
        String memoryPrompt = "";
        if (isAutoMemoryEnabled(chatModelConfig)) {
            Path memoriesDir = resolveMemoriesDir(chatModelConfig.getOtherTool(), dynamicContext, agentId);
            memoryPrompt = loadMemorySystemPrompt(memoriesDir);
        }

        for (AiAgentConfigTableVO.Module.Agent agentConfig : agentList) {
            String instruction = StringUtils.defaultString(agentConfig.getInstruction());
            if (StringUtils.isNotBlank(memoryPrompt)) {
                instruction = instruction + "\n\n" + memoryPrompt;
            }

            // 每个子智能体独立构建工具列表：公共 MCP/skills 连接复用，本地工具按作用域重建，
            // 再按当前智能体的 disabled-tools 剔除不需要的工具。
            List<BaseTool> adkTools = constructToolCallbacks(chatModelConfig, dynamicContext, agentId,
                    agentConfig.getName(), agentConfig.getDisabledTools());

            LlmAgent.Builder agentBuilder = LlmAgent.builder()
                    .name(agentConfig.getName())
                    .description(agentConfig.getDescription())
                    // 系统提示词
                    .instruction(instruction)
                    // AI 回答的键名 通过这个获取输出结果
                    .outputKey(agentConfig.getOutputKey());


            // 工具注册到 LlmAgent，由 ADK 执行，可触发工具回调
            agentBuilder.model(new SpringAiLlm(chatModel)).tools(adkTools);

            // RAG 预检索模式：不注册检索工具，每次模型调用前把检索结果临时追加到系统提示词
            if (ragCallback != null) {
                agentBuilder.beforeModelCallbackSync(ragCallback);
            }

            dynamicContext.getAgentGroups().put(agentConfig.getName(), agentBuilder.build());
        }
        return router(requestParameter, dynamicContext);
    }

    /**
     * 获取待执行策略(下一跳节点处理器)。
     *
     * <p>典型实现:读取 {@code dynamicContext} 中共享的数据(如异步加载的账户标签、
     * 授信状态、用户等级),结合入参做规则判断,返回对应的子节点
     * {@link StrategyHandler};若当前节点是叶子节点(无后续分支),返回
     * {@code defaultStrategyHandler} 或 {@code null} 表示链路终止。</p>
     *
     * @param requestParameter 入参
     * @param dynamicContext   上下文(节点间传递、共享的数据)
     * @return 下一跳策略处理器;返回 null 时由路由器的默认处理器兜底
     * @throws Exception 选路过程中可能抛出的异常(如依赖数据缺失)
     */
    @Override
    public StrategyHandler<ArmoryCommandEntity, DefaultArmoryFactory.DynamicContext, AiAgentRegisterVO> get(ArmoryCommandEntity requestParameter, DefaultArmoryFactory.DynamicContext dynamicContext) throws Exception {
        return agentWorkflowNode;
    }

    /**
     * 无作用域上下文的便捷入口（测试/兼容使用）。
     */
    public List<BaseTool> constructToolCallbacks(AiAgentConfigTableVO.Module.ChatModel chatModelConfig) throws Exception {
        return constructToolCallbacks(chatModelConfig, new DefaultArmoryFactory.DynamicContext(), null);
    }

    /**
     * 按配置构建全部工具（共享 MCP/skills + 作用域本地工具），去重后适配成 ADK BaseTool。
     *
     * @param chatModelConfig 会话模型配置
     * @param dynamicContext  装配上下文；按会话重建时携带 userId/sessionId 与共享工具
     * @param agentId         智能体 ID，用于拼接会话工作区/用户记忆目录
     */
    public List<BaseTool> constructToolCallbacks(AiAgentConfigTableVO.Module.ChatModel chatModelConfig,
                                                 DefaultArmoryFactory.DynamicContext dynamicContext,
                                                 String agentId) throws Exception {
        return constructToolCallbacks(chatModelConfig, dynamicContext, agentId, null, null);
    }

    /**
     * 按配置构建全部工具，并按当前智能体的 disabled-tools 过滤。
     *
     * @param agentName     子智能体名称，仅用于日志与告警
     * @param disabledTools 当前智能体禁用的工具名；null/空表示不限制
     */
    public List<BaseTool> constructToolCallbacks(AiAgentConfigTableVO.Module.ChatModel chatModelConfig,
                                                 DefaultArmoryFactory.DynamicContext dynamicContext,
                                                 String agentId,
                                                 String agentName,
                                                 List<String> disabledTools) throws Exception {
        String displayName = StringUtils.defaultIfBlank(agentName,
                StringUtils.defaultIfBlank(agentId, "unknown"));
        Set<String> disabledToolNames = normalizeToolNames(disabledTools);
        // 记录真正命中的禁用项；未命中的通常是工具名拼写错误，装配结束后统一告警
        Set<String> matchedDisabledToolNames = new HashSet<>();

        // 1. Agent 级共享工具：MCP + skills（按会话重建时复用，避免重复建连）
        List<ToolCallback> shared = dynamicContext.getSharedToolCallbacks();
        if (shared == null) {
            shared = new ArrayList<>();
            collectMcpToolCallbacks(shared, chatModelConfig.getToolMcpList());
            collectSkillToolCallbacks(shared, chatModelConfig.getToolSkillsList());
            collectRagToolCallbacks(shared, chatModelConfig);
            dynamicContext.setSharedToolCallbacks(new ArrayList<>(shared));
        }
        List<ToolCallback> toolCallbackList = new ArrayList<>(shared);

        // 2. 当前作用域的本地工具
        AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool = chatModelConfig.getOtherTool();
        if (otherTool != null) {
            toolCallbackList.addAll(buildLocalToolCallbacks(otherTool, dynamicContext, agentId));
        }

        // 3. 按当前智能体的 disabled-tools 剔除。必须在去重和 Task 子代理装配之前，
        // 否则被禁用的工具仍会通过 Task 子代理的 availableTools 暴露给模型。
        toolCallbackList = filterDisabledToolCallbacks(toolCallbackList, disabledToolNames,
                displayName, matchedDisabledToolNames);

        // OpenAI 兼容接口要求 function name 唯一；MCP / skills / 本地工具可能返回同名定义，
        // 这里按名称去重（保留第一个），否则请求会报 400: Tool names must be unique。
        List<ToolCallback> uniqueToolCallbacks = distinctByToolName(toolCallbackList);

        // ToolCallListeners 是 ToolCallback 装饰器：
        // 在转换为 ADK BaseTool 之前包一层，ADK 执行工具时的入参、结果、耗时和异常都能被观察到。
        if (otherTool != null && otherTool.isToolCallListeners()) {
            uniqueToolCallbacks = ToolCallListeners.wrapAll(uniqueToolCallbacks, defaultToolCallListener());
        }

        // 本地子代理工具（Task / TaskOutput）：必须在转 ADK BaseTool 之前加入。
        // 子代理工具依赖当前作用域的工具列表与 ChatModel，因此只在按会话装配时创建。
        List<ToolCallback> subagentToolCallbacks = buildSubagentToolCallbacks(
                otherTool, dynamicContext, uniqueToolCallbacks);
        if (!subagentToolCallbacks.isEmpty()) {
            // Task 工具本身也可能被当前智能体禁用
            subagentToolCallbacks = filterDisabledToolCallbacks(subagentToolCallbacks, disabledToolNames,
                    displayName, matchedDisabledToolNames);
            if (otherTool != null && otherTool.isToolCallListeners()) {
                subagentToolCallbacks = ToolCallListeners.wrapAll(
                        subagentToolCallbacks, defaultToolCallListener());
            }
            List<ToolCallback> mergedToolCallbacks = new ArrayList<>(uniqueToolCallbacks);
            mergedToolCallbacks.addAll(subagentToolCallbacks);
            uniqueToolCallbacks = distinctByToolName(mergedToolCallbacks);
        }

        // 转换为 ADK BaseTool
        List<BaseTool> adkTools = new ArrayList<>(uniqueToolCallbacks.size() + 1);
        for (ToolCallback toolCallback : uniqueToolCallbacks) {
            adkTools.add(new SpringAiTool(toolCallback));
        }

        // filterDisabledToolCallbacks 链路，先统一收集，再按 disabled-tools 过滤。
        List<BaseTool> nativeAdkTools = new ArrayList<>();

        // 谷歌 ADK 工具
        List<AiAgentConfigTableVO.Module.ChatModel.ToolAdk> toolAdkList = chatModelConfig.getToolAdkList();
        if (CollectionUtils.isNotEmpty(toolAdkList)) {
            for (AiAgentConfigTableVO.Module.ChatModel.ToolAdk toolAdkConfig : toolAdkList) {
                Object bean = getBean(toolAdkConfig.getAdkToolInstanceName());
                for (String toolName : toolAdkConfig.getToolNames()) {
                    nativeAdkTools.add(FunctionTool.create(bean, toolName));
                }
            }
        }

        // HYBRID 的补充检索工具直接实现 ADK BaseTool（需要 ToolContext），
        // 不经过 SpringAiTool；工具名需要与已有工具去重。
        AiAgentConfigTableVO.Module.ChatModel.Rag rag = chatModelConfig.getRag();
        if (isRagHybridMode(rag)) {
            nativeAdkTools.add(ragSupplementToolFactory.create(rag));
        }

        // 先过滤禁用工具，再做名称冲突检查：被禁用的工具本就不会装配，无需因其重名而中断装配。
        nativeAdkTools = filterDisabledBaseTools(nativeAdkTools, disabledToolNames,
                displayName, matchedDisabledToolNames);
        for (BaseTool nativeAdkTool : nativeAdkTools) {
            boolean nameConflict = adkTools.stream()
                    .anyMatch(tool -> tool.name().equals(nativeAdkTool.name()));
            if (nameConflict) {
                throw new AgentException("ADK 工具名与已有工具冲突: " + nativeAdkTool.name());
            }
            adkTools.add(nativeAdkTool);
        }

        // 配置了但未命中的工具名通常是拼写错误，提示出来避免“以为禁用了其实没生效”
        for (String disabledToolName : disabledToolNames) {
            if (!matchedDisabledToolNames.contains(disabledToolName)) {
                log.warn("智能体[{}] disabled-tools 中的工具 [{}] 未匹配任何已装配工具，请检查工具名（当前工具列表: {}）",
                        displayName, disabledToolName, adkTools.stream().map(BaseTool::name).toList());
            }
        }

        log.info("智能体[{}] 最终工具列表: {}", displayName,
                adkTools.stream().map(BaseTool::name).toList());
        return adkTools;
    }

    /**
     * 收集 MCP 工具；按配置剔除当前应用无权限使用的可选参数。
     */
    private void collectMcpToolCallbacks(List<ToolCallback> out,
                                         List<AiAgentConfigTableVO.Module.ChatModel.ToolMcp> toolMcpList) throws Exception {
        if (CollectionUtils.isEmpty(toolMcpList)) {
            return;
        }
        for (AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp : toolMcpList) {
            IToolMcpCreateService toolMcpCreateService = defaultMcpClientFactory.getToolMcpCreateService(toolMcp);
            ToolCallback[] toolCallbacks = toolMcpCreateService.buildToolCallback(toolMcp);

            // 部分 MCP 服务声明了当前应用无权限使用的可选参数，大模型自动填充会导致服务端报错，
            // 这里按配置在调用前剔除这些参数（两种执行模式都生效）。
            Set<String> ignoredParameters = CollectionUtils.isEmpty(toolMcp.getIgnoredParameters())
                    ? Set.of() : new HashSet<>(toolMcp.getIgnoredParameters());

            for (ToolCallback toolCallback : toolCallbacks) {
                out.add(ignoredParameters.isEmpty()
                        ? toolCallback
                        : new IgnoredParameterToolCallback(toolCallback, ignoredParameters));
            }
        }
    }

    /**
     * 收集 skills 工具。
     */
    private void collectSkillToolCallbacks(List<ToolCallback> out,
                                           List<AiAgentConfigTableVO.Module.ChatModel.ToolSkills> toolSkillsList) {
        if (CollectionUtils.isEmpty(toolSkillsList)) {
            return;
        }
        for (AiAgentConfigTableVO.Module.ChatModel.ToolSkills toolSkills : toolSkillsList) {
            out.addAll(List.of(toolSkillsCreateService.buildToolCallbacks(toolSkills)));
        }
    }

    /**
     * 收集 RAG 检索工具。
     *
     * <p>只有工具模式（{@code mode=TOOL}）才注册工具；
     * 预检索模式（{@code mode=ALWAYS}）不注册，由 {@link RagBeforeModelCallback}
     * 在模型调用前注入上下文。</p>
     */
    private void collectRagToolCallbacks(List<ToolCallback> out,
                                         AiAgentConfigTableVO.Module.ChatModel chatModelConfig) {
        AiAgentConfigTableVO.Module.ChatModel.Rag rag = chatModelConfig.getRag();
        if (!isRagToolMode(rag)) {
            return;
        }
        out.add(ragToolFactory.create(rag));
    }

    /**
     * 校验 RAG 配置。
     */
    private static void validateRag(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        if (rag == null || rag.getMode() == null || RagMode.NONE == rag.getMode()) {
            return;
        }
        if (StringUtils.isBlank(rag.getVectorStoreName())) {
            throw new AgentException("RAG 已启用，但 chat-model.rag.vector-store-name 未配置");
        }
    }

    /**
     * 工具模式：注册检索工具，由模型自行决定是否调用。
     */
    private static boolean isRagToolMode(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        return rag != null && RagMode.TOOL == rag.getMode();
    }

    /**
     * 预检索模式：每轮用户提问前自动检索并注入系统提示词。
     */
    private static boolean isRagAlwaysMode(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        return rag != null && RagMode.ALWAYS == rag.getMode();
    }

    /**
     * 混合模式：预检索 + 受控的补充检索工具。
     */
    private static boolean isRagHybridMode(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        return rag != null && RagMode.HYBRID == rag.getMode();
    }

    /**
     * 构建本地工具（文件系统 / 搜索 / Shell / 目录列表 / Todo / AutoMemory）。
     */
    private List<ToolCallback> buildLocalToolCallbacks(AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool,
                                                       DefaultArmoryFactory.DynamicContext dynamicContext,
                                                       String agentId) {
        List<ToolCallback> out = new ArrayList<>();
        Path workspacePath = resolveWorkspace(otherTool, dynamicContext, agentId);
        Workspace workspace = workspacePath == null ? null : Workspace.local(workspacePath);

        if (otherTool.isGlobTool()) {
            GlobTool.Builder builder = GlobTool.builder();
            addLocalTool(out, workspace, builder::workspace, builder::build);
        }
        if (otherTool.isFileSystemTools()) {
            FileSystemTools.Builder builder = FileSystemTools.builder();
            addLocalTool(out, workspace, builder::workspace, builder::build);
        }
        if (otherTool.isGrepTool()) {
            GrepTool.Builder builder = GrepTool.builder();
            addLocalTool(out, workspace, builder::workspace, builder::build);
        }
        if (otherTool.isShellTool()) {
            // 模板装配阶段提醒一次即可，避免每个会话重复刷日志
            if (!otherTool.isShellCleanEnvironment() && !dynamicContext.isSessionScoped()) {
                log.warn("智能体[{}] 已开启 Shell 工具但未清理环境变量，子进程可能读取 JVM 中的密钥；"
                        + "生产环境建议开启 shellCleanEnvironment", agentId);
            }
            // 通过 ExecBackend 装配 Shell：默认仍在宿主机执行，但开启 cleanEnvironment 后
            // 子进程不再继承 JVM 的 DEEPSEEK_API_KEY、数据库密码等敏感环境变量。
            LocalExecBackend.Builder backendBuilder = LocalExecBackend.builder()
                    .workingDirectory(workspacePath)
                    .cleanEnvironment(otherTool.isShellCleanEnvironment());
            if (otherTool.getShellEnvironment() != null) {
                backendBuilder.environment(otherTool.getShellEnvironment());
            }
            out.addAll(List.of(ToolCallbacks.from(
                    ShellTools.builder().execBackend(backendBuilder.build()).build())));
        }
        if (otherTool.isListDirectoryTool()) {
            ListDirectoryTool.Builder builder = ListDirectoryTool.builder();
            addLocalTool(out, workspace, builder::workspace, builder::build);
        }
        if (otherTool.isTodoWriteTool()) {
            // TodoWriteTool 与 workspace 无关：事件处理器始终生效，用于任务进度展示/日志
            TodoWriteTool todoWriteTool = TodoWriteTool.builder()
                    .todoEventHandler(todos -> log.info("TodoWriteTool 处理任务: {}", todos))
                    .build();
            out.addAll(List.of(ToolCallbacks.from(todoWriteTool)));
        }
        if (otherTool.isAutoMemoryTool()) {
            Path memoriesDir = resolveMemoriesDir(otherTool, dynamicContext, agentId);
            createDirectories(memoriesDir, "记忆目录");
            AutoMemoryTools memoryTools = AutoMemoryTools.builder()
                    .memoriesDir(memoriesDir)
                    .build();
            out.addAll(List.of(ToolCallbacks.from(memoryTools)));
            log.info("AutoMemory 启用，记忆目录: {}", memoriesDir);
        }
        return out;
    }

    /**
     * 构建 Claude 风格 Task / TaskOutput 子代理工具。
     *
     * <p>只在按会话装配时创建：模板装配阶段的本地工具不会用于真实对话，
     * 提前创建 TaskRepository 线程池会造成资源泄漏。</p>
     *
     * <p>子代理通过 Spring AI ChatClient 执行，不经过 ADK Runner，因此不会触发
     * ADK 插件和 RAG always/hybrid 的预检索回调；RAG tool 模式的检索工具仍会
     * 通过 availableTools 传入子代理。</p>
     *
     * @param otherTool      当前 Agent 的其他工具配置，可为 null
     * @param dynamicContext 装配上下文
     * @param availableTools 当前已装配的工具（尚未包含 Task / TaskOutput）
     * @return Task / TaskOutput 工具；未启用或非会话级装配时返回空列表
     */
    private List<ToolCallback> buildSubagentToolCallbacks(
            AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool,
            DefaultArmoryFactory.DynamicContext dynamicContext,
            List<ToolCallback> availableTools) {
        if (otherTool == null || !otherTool.isSubagentTool() || !dynamicContext.isSessionScoped()) {
            return List.of();
        }
        ChatModel chatModel = dynamicContext.getChatModel();
        if (chatModel == null) {
            log.warn("subagentTool 已开启，但当前装配上下文没有 ChatModel，跳过 Task 工具装配");
            return List.of();
        }

        // 子代理使用同一个 ChatModel；"default" 是 ClaudeSubagentExecutor 要求的默认 provider 键。
        Map<String, ChatClient.Builder> chatClientBuilders =
                Map.of("default", ChatClient.builder(chatModel));
        List<String> skillsDirectories = otherTool.getSubagentSkillsDirectories() == null
                ? List.of() : otherTool.getSubagentSkillsDirectories();

        // 子代理不能再拿到 Task / TaskOutput，避免递归调用。
        ClaudeSubagentExecutor subagentExecutor = new ClaudeSubagentExecutor(
                chatClientBuilders, availableTools, skillsDirectories) {
            @Override
            protected ChatClient.Builder doFindChatClientBuilder(ClaudeSubagentDefinition subagent) {
                // 内置 Plan/Bash 子代理的 frontmatter 是 model: default；
                // 直接透传会被当成真实模型名，DeepSeek 等非 Anthropic 提供商会报错。
                String model = subagent.getModel();
                if (StringUtils.isBlank(model) || "default".equalsIgnoreCase(model)) {
                    return chatClientBuilders.get("default");
                }
                return super.doFindChatClientBuilder(subagent);
            }
        };

        List<SubagentReference> references = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(otherTool.getSubagentDefinitions())) {
            for (String path : otherTool.getSubagentDefinitions()) {
                if (StringUtils.isNotBlank(path)) {
                    references.add(new SubagentReference(path, ClaudeSubagentDefinition.KIND));
                }
            }
        }

        // 子代理后台任务使用独立 daemon 线程池；Runner 淘汰/删除时 shutdownNow，
        // 避免 DefaultTaskRepository.shutdown() 的 60 秒 awaitTermination 阻塞调用线程。
        ExecutorService taskExecutor = Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "agent-subagent-task");
            thread.setDaemon(true);
            return thread;
        });
        DefaultTaskRepository taskRepository = new DefaultTaskRepository(taskExecutor, false);

        try {
            ToolCallback taskTool = TaskTool.builder()
                    .subagentTypes(new SubagentType(new ClaudeSubagentResolver(), subagentExecutor))
                    .subagentReferences(references)
                    .taskRepository(taskRepository)
                    .build();
            ToolCallback taskOutputTool = TaskOutputTool.builder()
                    .taskRepository(taskRepository)
                    .build();

            dynamicContext.addCloseable(() -> {
                taskRepository.clear();
                taskExecutor.shutdownNow();
            });
            log.info("Task 子代理装配完成，自定义定义 {} 个，技能目录 {} 个",
                    references.size(), skillsDirectories.size());
            return List.of(taskTool, taskOutputTool);
        } catch (RuntimeException e) {
            taskRepository.clear();
            taskExecutor.shutdownNow();
            throw new AgentException("Task 子代理装配失败", e);
        }
    }

    /**
     * 解析当前作用域的工作目录。
     *
     * <p>按会话装配且配置了 workspaceRoot 时：{workspaceRoot}/{agentId}/{userId}/{sessionId}；
     * 否则回退到固定的 workspace（所有会话共享，仅适合单用户/本地测试）。</p>
     */
    private Path resolveWorkspace(AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool,
                                  DefaultArmoryFactory.DynamicContext dynamicContext,
                                  String agentId) {
        boolean scoped = dynamicContext != null
                && dynamicContext.isSessionScoped()
                && StringUtils.isNotBlank(dynamicContext.getUserId())
                && StringUtils.isNotBlank(dynamicContext.getSessionId());

        if (scoped && StringUtils.isNotBlank(otherTool.getWorkspaceRoot())) {
            Path dir = Path.of(otherTool.getWorkspaceRoot(),
                    safeSegment(agentId),
                    safeSegment(dynamicContext.getUserId()),
                    safeSegment(dynamicContext.getSessionId()));
            createDirectories(dir, "会话工作目录");
            return dir;
        }
        if (scoped) {
            log.warn("智能体[{}]未配置 workspaceRoot，文件/搜索/Shell 工具将退化为共享工作目录，多用户场景请配置", agentId);
        }
        String workspace = otherTool.getWorkspace();
        if (StringUtils.isBlank(workspace)) {
            return null;
        }
        Path dir = Path.of(workspace);
        createDirectories(dir, "工作目录");
        return dir;
    }

    /**
     * 解析 AutoMemory 的记忆目录。
     *
     * <p>优先 memoriesRoot/{agentId}/{userId}；其次固定 memoriesDir；
     * 都未配置时落在 ./data/agent-memories/{agentId}/{userId}，避免使用 /memories 落到盘根。</p>
     */
    private Path resolveMemoriesDir(AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool,
                                    DefaultArmoryFactory.DynamicContext dynamicContext,
                                    String agentId) {
        String userId = dynamicContext == null ? null : dynamicContext.getUserId();
        String userSegment = StringUtils.isBlank(userId) ? "default" : safeSegment(userId);

        if (StringUtils.isNotBlank(otherTool.getMemoriesRoot())) {
            return Path.of(otherTool.getMemoriesRoot(), safeSegment(agentId), userSegment);
        }
        if (StringUtils.isNotBlank(otherTool.getMemoriesDir())) {
            return Path.of(otherTool.getMemoriesDir());
        }
        return Path.of("data", "agent-memories", safeSegment(agentId), userSegment);
    }

    /**
     * 构建单个本地工具并转换为 ToolCallback。
     *
     * <p>workspace 为空时不调用 {@code builder.workspace(...)}，即不限制目录。</p>
     *
     * @param out                 工具回调收集列表
     * @param workspace           工作目录；null 表示不限制
     * @param workspaceConfigurer 把 workspace 设置到具体 builder 的方法引用
     * @param toolSupplier        构建工具对象的方法引用
     */
    private static void addLocalTool(List<ToolCallback> out,
                                     Workspace workspace,
                                     Consumer<Workspace> workspaceConfigurer,
                                     Supplier<?> toolSupplier) {
        if (workspace != null) {
            workspaceConfigurer.accept(workspace);
        }
        out.addAll(List.of(ToolCallbacks.from(toolSupplier.get())));
    }

    /**
     * 规范化智能体的 disabled-tools：去空白、忽略空串。
     */
    private static Set<String> normalizeToolNames(List<String> toolNames) {
        if (CollectionUtils.isEmpty(toolNames)) {
            return Set.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String toolName : toolNames) {
            if (StringUtils.isNotBlank(toolName)) {
                normalized.add(toolName.trim());
            }
        }
        return normalized;
    }

    /**
     * 按当前智能体的 disabled-tools 剔除原生 ADK 工具（FunctionTool / RAG 补充检索工具等）。
     *
     * <p>这些工具不走 Spring AI ToolCallback 链路，无法复用
     * {@link #filterDisabledToolCallbacks}，因此按 {@link BaseTool#name()} 单独过滤。</p>
     */
    private List<BaseTool> filterDisabledBaseTools(List<BaseTool> tools,
                                                   Set<String> disabledToolNames,
                                                   String agentName,
                                                   Set<String> matchedDisabledToolNames) {
        if (disabledToolNames.isEmpty() || tools.isEmpty()) {
            return tools;
        }
        List<BaseTool> filtered = new ArrayList<>(tools.size());
        for (BaseTool tool : tools) {
            if (disabledToolNames.contains(tool.name())) {
                matchedDisabledToolNames.add(tool.name());
                log.info("智能体[{}] 禁用工具 [{}]", agentName, tool.name());
                continue;
            }
            filtered.add(tool);
        }
        return filtered;
    }


    /**
     * 按当前智能体的 disabled-tools 剔除工具，并记录真正命中的工具名。
     */
    private List<ToolCallback> filterDisabledToolCallbacks(List<ToolCallback> toolCallbacks,
                                                           Set<String> disabledToolNames,
                                                           String agentName,
                                                           Set<String> matchedDisabledToolNames) {
        if (disabledToolNames.isEmpty()) {
            return toolCallbacks;
        }
        List<ToolCallback> filtered = new ArrayList<>(toolCallbacks.size());
        for (ToolCallback toolCallback : toolCallbacks) {
            String toolName = toolCallback.getToolDefinition().name();
            if (disabledToolNames.contains(toolName)) {
                matchedDisabledToolNames.add(toolName);
                log.info("智能体[{}] 禁用工具 [{}]", agentName, toolName);
                continue;
            }
            filtered.add(toolCallback);
        }
        return filtered;
    }

    /**
     * 按工具名去重，保留第一个。
     */
    private List<ToolCallback> distinctByToolName(List<ToolCallback> toolCallbackList) {
        Map<String, ToolCallback> uniqueToolCallbacks = new LinkedHashMap<>();
        for (ToolCallback toolCallback : toolCallbackList) {
            String toolName = toolCallback.getToolDefinition().name();
            if (uniqueToolCallbacks.putIfAbsent(toolName, toolCallback) != null) {
                log.warn("检测到重复工具名 [{}]，已忽略重复定义", toolName);
            }
        }
        log.info("Ai Agent 装配工具列表: {}", uniqueToolCallbacks.keySet());
        return new ArrayList<>(uniqueToolCallbacks.values());
    }

    /**
     * 防止 userId / sessionId 中的特殊字符破坏目录层级。
     */
    private static String safeSegment(String value) {
        String segment = StringUtils.defaultIfBlank(value, "default");
        segment = segment.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (".".equals(segment) || "..".equals(segment)) {
            return "default";
        }
        return segment;
    }

    private static void createDirectories(Path dir, String desc) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new AgentException("创建" + desc + "失败: " + dir, e);
        }
    }

    private static boolean isAutoMemoryEnabled(AiAgentConfigTableVO.Module.ChatModel chatModelConfig) {
        AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool = chatModelConfig.getOtherTool();
        return otherTool != null && otherTool.isAutoMemoryTool();
    }

    /**
     * 加载 AutoMemory 配套系统提示词（jar 内 classpath:/prompt/AUTO_MEMORY_TOOLS_SYSTEM_PROMPT.md），
     * 并把记忆根目录占位符替换成当前作用域的真实目录。
     */
    private static String loadMemorySystemPrompt(Path memoriesDir) {
        String template = loadMemorySystemPromptTemplate();
        return template.replace("{MEMORIES_ROOT_DIERCTORY}", memoriesDir.toString());
    }

    private static String loadMemorySystemPromptTemplate() {
        if (MEMORY_SYSTEM_PROMPT == null) {
            try {
                MEMORY_SYSTEM_PROMPT = new ClassPathResource("prompt/AUTO_MEMORY_TOOLS_SYSTEM_PROMPT.md")
                        .getContentAsString(StandardCharsets.UTF_8);
            } catch (IOException e) {
                log.warn("加载 AutoMemory 系统提示词失败，记忆工具将缺少使用约定", e);
                MEMORY_SYSTEM_PROMPT = "";
            }
        }
        return MEMORY_SYSTEM_PROMPT;
    }

    /**
     * 默认工具调用监听器：记录工具名、入参、结果、耗时和异常。
     *
     * <p>注意：监听器方法内部不要抛异常（见 ToolCallListener 源码约定）：
     * beforeCall 抛异常会阻止工具执行，afterCall 抛异常会丢弃已经成功产生的结果。</p>
     */
    private ToolCallListener defaultToolCallListener() {
        return new ToolCallListener() {
            @Override
            public Object beforeCall(String toolName, String toolInput) {
                log.info("工具调用开始: name={}, input={}", toolName, toolInput);
                return System.nanoTime();
            }

            @Override
            public void afterCall(Object context, String toolName, String toolInput, String result) {
                log.info("工具调用完成: name={}, cost={}ms, result={}", toolName,
                        elapsedMs(context), StringUtils.abbreviate(result, 500));
            }

            @Override
            public String onError(Object context, String toolName, String toolInput, RuntimeException exception) {
                log.error("工具调用失败: name={}, input={}, cost={}ms",
                        toolName, toolInput, elapsedMs(context), exception);
                // 返回非空字符串：把失败作为工具结果返回给模型，让 agent 继续决策；
                // 返回 null 则继续抛出异常，ADK 侧会收到错误。
                return "工具执行失败: " + exception.getMessage();
            }

            @Override
            public void afterCompletion(Object context, String toolName, String toolInput) {
                log.debug("工具调用结束: name={}, cost={}ms", toolName, elapsedMs(context));
            }

            private long elapsedMs(Object context) {
                return context instanceof Long start ? (System.nanoTime() - start) / 1_000_000 : -1L;
            }
        };
    }
}
