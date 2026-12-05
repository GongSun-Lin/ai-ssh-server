package cn.csl.domain.agent.service.armory.node;

import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.service.armory.AbstractArmorySupport;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import cn.csl.types.exception.AgentException;
import com.csl.wrench3.design.framework.tree.Context;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.google.adk.agents.BaseAgent;
import com.google.adk.artifacts.InMemoryArtifactService;
import com.google.adk.memory.InMemoryMemoryService;
import com.google.adk.plugins.BasePlugin;
import com.google.adk.runner.Runner;
import com.google.adk.sessions.BaseSessionService;
import com.google.common.collect.ImmutableList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/11/27 17:58
 * @Description: 运行节点
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class RunnerNode extends AbstractArmorySupport {

    /**
     * 全局共享的 SessionService（MySQL 或内存实现由 AdkSessionServiceConfig 决定）。
     */
    private final BaseSessionService sessionService;

    /**
     * 业务流程受理(模板方法,子类必实现)。
     *
     * <p>节点核心业务:处理自身业务逻辑(可读取 {@link Context} 中异步加载的数据),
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
        log.info("Ai Agent 装配操作 - RunnerNode");
        AiAgentConfigTableVO aiAgentConfigTableVO = requestParameter.getAiAgentConfigTableVO();
        // 获取智能体配置信息
        String appName = aiAgentConfigTableVO.getAppName();
        AiAgentConfigTableVO.Agent agent = aiAgentConfigTableVO.getAgent();
        String agentId = agent.getAgentId();
        String agentName = agent.getAgentName();
        String agentDesc = agent.getAgentDesc();

        Runner runner = getRunner(dynamicContext, aiAgentConfigTableVO, appName);

        // 创建 AiAgent 注册对象
        AiAgentRegisterVO aiAgentRegisterVO = AiAgentRegisterVO.builder()
                .appName(appName)
                .agentId(agentId)
                .agentName(agentName)
                .agentDesc(agentDesc)
                .runner(runner)
                // 供按会话重建运行时复用，避免重复创建客户端/MCP 连接
                .config(aiAgentConfigTableVO)
                .chatModel(dynamicContext.getChatModel())
                .openAiClient(dynamicContext.getOpenAiClient())
                .sharedToolCallbacks(dynamicContext.getSharedToolCallbacks())
                // 会话级运行时创建的线程池等资源，交给 AgentRunnerService 统一关闭
                .closeables(dynamicContext.getCloseables())
                .build();

        // 只有 Agent 级模板才注册为全局 Bean；按会话重建的运行时不覆盖模板
        if (!dynamicContext.isSessionScoped()) {
            registerBean(agentId, AiAgentRegisterVO.class, aiAgentRegisterVO);
        }
        // 返回注册对象
        return aiAgentRegisterVO;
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
        return defaultStrategyHandler;
    }

    /**
     * 构建 Runner，并注入全局共享的 SessionService。
     *
     * <p>不能再用 InMemoryRunner：它在构造器内部硬编码 new InMemorySessionService()，
     * 无法注入 MySQL 实现。这里用 Runner.builder() 显式注入 sessionService，
     * 同时保留 InMemoryRunner 原有的 artifactService/memoryService 默认行为。</p>
     */
    private Runner getRunner(DefaultArmoryFactory.DynamicContext dynamicContext,
                             AiAgentConfigTableVO aiAgentConfigTableVO,
                             String appName) {
        // 获取上下文对象
        AiAgentConfigTableVO.Module.Runner runnerConfig = aiAgentConfigTableVO.getModule().getRunner();

        if (runnerConfig == null) {
            log.error("应用{}的runner配置不能为空！", appName);
            throw new AgentException(String.format("应用%s的runner配置不能为空！", appName));
        }
        // 获取智能体名称
        String agentName = runnerConfig.getAgentName();
        if (StringUtils.isBlank(agentName)) {
            log.error("应用{}的runner不能为空！", appName);
            throw new AgentException(String.format("应用%s的runner不能为空！", appName));
        }
        BaseAgent baseAgent = dynamicContext.getAgentGroups().get(agentName);
        List<BasePlugin> plugins;
        // 获取插件名称列表
        List<String> pluginNameList = runnerConfig.getPluginNameList();
        if (CollectionUtils.isNotEmpty(pluginNameList)) {
            plugins = new ArrayList<>();
            for (String pluginName : pluginNameList) {
                BasePlugin basePlugin = getBean(pluginName);
                plugins.add(basePlugin);
            }
        } else {
            plugins = ImmutableList.of();
        }

        return Runner.builder()
                .agent(baseAgent)
                .appName(appName)
                .artifactService(new InMemoryArtifactService())
                .sessionService(sessionService)
                .memoryService(new InMemoryMemoryService())
                .plugins(plugins)
                .build();
    }
}
