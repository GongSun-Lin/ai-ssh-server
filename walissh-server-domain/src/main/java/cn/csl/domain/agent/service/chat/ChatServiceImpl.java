package cn.csl.domain.agent.service.chat;

import cn.csl.domain.agent.adapter.port.AgentSessionQueryPort;
import cn.csl.domain.agent.model.entity.ChatCommandEntity;
import cn.csl.domain.agent.model.valobj.AgentSessionDetailVO;
import cn.csl.domain.agent.model.valobj.AgentSessionPageVO;
import cn.csl.domain.agent.model.valobj.AgentStreamEvent;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.model.valobj.enums.AgentEventType;
import cn.csl.domain.agent.service.IChatService;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import cn.csl.domain.agent.service.armory.matter.tools.SshExecuteAdkTool;
import cn.csl.domain.agent.service.chat.converter.AgentStreamEventConverter;
import cn.csl.domain.agent.service.runtime.AgentRunnerService;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.enums.file.FileUploadBizEnum;
import cn.csl.types.exception.AgentException;
import com.google.adk.agents.RunConfig;
import com.google.adk.events.Event;
import com.google.adk.runner.Runner;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import io.reactivex.rxjava3.core.Flowable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * @Author 陈世流
 * @Date 2026/11/30 11:23
 * @Description: 对话服务实现类
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ChatServiceImpl implements IChatService {
    private final DefaultArmoryFactory defaultArmoryFactory;
    private final AgentRunnerService agentRunnerService;
    private final AgentSessionQueryPort agentSessionQueryPort;
    /**
     * 模型角色
     */
    private static final String MODEL_ROLE = "model";
    /**
     * 用户角色
     */
    private static final String USER_ROLE = "user";

    /**
     * 创建会话
     *
     * @param agentId
     * @param userId
     * @return
     */
    @Override
    public String createSession(String agentId, String userId) {
        return createSession(agentId, userId, null);
    }

    /**
     * 创建会话。标题为空时，由首条用户消息自动生成（见 MysqlSessionStore.appendEvent）。
     */
    @Override
    public String createSession(String agentId, String userId, String title) {
        // 参数校验
        if (StringUtils.isAnyBlank(agentId, userId)) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "agentID 或 userID 为空!");
        }
        String normalizedTitle = StringUtils.trimToNull(title);
        if (normalizedTitle != null && normalizedTitle.length() > 255) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "标题长度不能超过255");
        }

        // 获取智能体注册信息
        AiAgentRegisterVO aiAgentRegisterVO = getAiAgentRegisterVO(agentId);

        String appName = aiAgentRegisterVO.getAppName();
        // 每次调用都创建新会话（会话 ID 由服务端预生成，便于确定会话工作区）；
        // 长期记忆按 userId 隔离，因此同一用户跨会话仍能共享 AutoMemory。
        String newSessionId = UUID.randomUUID().toString().replace("-", "");
        Runner runner = agentRunnerService.createRunner(agentId, userId, newSessionId);
        String sessionId = runner.sessionService()
                .createSession(appName, userId, Map.of(), newSessionId)
                .blockingGet()
                .id();

        if (normalizedTitle != null
                && !agentSessionQueryPort.updateTitle(appName, userId, sessionId, normalizedTitle)) {
            log.warn("创建会话后设置标题失败: agentId={}, userId={}, sessionId={}",
                    agentId, userId, sessionId);
        }
        return sessionId;
    }

    @Override
    public AgentSessionDetailVO getSessionDetail(String agentId, String userId, String sessionId) {
        if (StringUtils.isAnyBlank(agentId, userId, sessionId)) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "agentId、userId、sessionId 不能为空");
        }
        String appName = getAiAgentRegisterVO(agentId).getAppName();
        AgentSessionDetailVO detail = agentSessionQueryPort.getSessionDetail(appName, userId, sessionId);
        if (detail == null) {
            throw new AgentException(ResponseCode.SESSION_NOT_FOUND);
        }
        return detail;
    }

    @Override
    public AgentSessionPageVO listSessions(String agentId, String userId,
                                           String keyword, int page, int pageSize) {
        if (StringUtils.isAnyBlank(agentId, userId)) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "agentId、userId 不能为空");
        }
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "分页参数不合法");
        }
        String appName = getAiAgentRegisterVO(agentId).getAppName();
        return agentSessionQueryPort.pageSessions(appName, userId, keyword, page, pageSize);
    }

    @Override
    public boolean deleteSession(String agentId, String userId, String sessionId) {
        if (StringUtils.isAnyBlank(agentId, userId, sessionId)) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "agentId、userId、sessionId 不能为空");
        }
        String appName = getAiAgentRegisterVO(agentId).getAppName();
        if (!agentSessionQueryPort.deleteSession(appName, userId, sessionId)) {
            throw new AgentException(ResponseCode.SESSION_NOT_FOUND);
        }
        agentRunnerService.removeRunner(agentId, userId, sessionId);
        return true;
    }

    @Override
    public void updateSessionTitle(String agentId, String userId, String sessionId, String title) {
        if (StringUtils.isAnyBlank(agentId, userId, sessionId)) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "agentId、userId、sessionId 不能为空");
        }
        String normalizedTitle = StringUtils.trimToNull(title);
        if (normalizedTitle == null) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "标题不能为空");
        }
        if (normalizedTitle.length() > 255) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "标题长度不能超过255");
        }
        String appName = getAiAgentRegisterVO(agentId).getAppName();
        if (!agentSessionQueryPort.updateTitle(appName, userId, sessionId, normalizedTitle)) {
            throw new AgentException(ResponseCode.SESSION_NOT_FOUND);
        }
    }

    /**
     * 处理消息
     *
     * @param chatCommandEntity
     * @return
     */
    @Override
    public List<String> handleMessage(ChatCommandEntity chatCommandEntity) {
        List<String> outputs = new ArrayList<>();
        String terminalSessionId = chatCommandEntity.getTerminalSessionId();
        if (StringUtils.isNotBlank(terminalSessionId)) {
            log.info("设置终端会话ID：{}", terminalSessionId);
            SshExecuteAdkTool.setCurrentTerminalSession(terminalSessionId);
        }
        // 阻塞收集流式结果
        runChat(chatCommandEntity, RunConfig.builder()
                .streamingMode(RunConfig.StreamingMode.NONE)
                .build())
                .flatMapIterable(AgentStreamEventConverter::convert)
                .filter(event -> event.getType() == AgentEventType.TEXT)
                .map(AgentStreamEvent::getText)
                .filter(StringUtils::isNotBlank)
                .blockingForEach(outputs::add);
        // 返回结果
        return outputs;
    }

    /**
     * 处理消息流
     *
     * @param chatCommandEntity
     * @return
     */
    @Override
    public Flowable<AgentStreamEvent> handleMessageStream(ChatCommandEntity chatCommandEntity) {
        String terminalSessionId = chatCommandEntity.getTerminalSessionId();
        AtomicBoolean sawPartialText = new AtomicBoolean(false);
        AtomicBoolean sawPartialThought = new AtomicBoolean(false);
        if (StringUtils.isNotBlank(terminalSessionId)) {
            log.info("设置终端会话ID：{}", terminalSessionId);
            SshExecuteAdkTool.setCurrentTerminalSession(terminalSessionId);
        }

        return runChat(chatCommandEntity, RunConfig.builder()
                .streamingMode(RunConfig.StreamingMode.SSE)
                .build())
                .flatMapIterable(event -> {
                    if (event.partial().orElse(false)) {
                        event.content().flatMap(Content::parts).ifPresent(parts -> {
                            for (Part part : parts) {
                                if (part.text().isEmpty()) {
                                    continue;
                                }
                                if (part.thought().orElse(false)) {
                                    sawPartialThought.set(true);
                                } else {
                                    sawPartialText.set(true);
                                }
                            }
                        });
                    }
                    // 聚合响应里的正文/思考在流式阶段已经下发过，避免重复推给前端
                    return AgentStreamEventConverter.convert(
                            event, sawPartialText.get(), sawPartialThought.get());
                })
                .doOnError(e -> log.error("流式对话失败", e));
    }

    // 私有辅助方法

    /**
     * 获取智能体注册信息，不存在时抛出异常
     *
     * @param agentId
     * @return
     */
    private AiAgentRegisterVO getAiAgentRegisterVO(String agentId) {
        AiAgentRegisterVO aiAgentRegisterVO = defaultArmoryFactory.getAiAgentRegisterVO(agentId);
        // 检查智能体注册信息是否为空
        if (null == aiAgentRegisterVO) {
            throw new AgentException(ResponseCode.E0001);
        }
        return aiAgentRegisterVO;
    }

    /**
     * 执行对话，返回事件流（流式/非流式共用同一套前置逻辑）
     *
     * @param chatCommandEntity
     * @return
     */
    private Flowable<Event> runChat(ChatCommandEntity chatCommandEntity, RunConfig runConfig) {
        if (null == chatCommandEntity) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "参数不能为空!");
        }
        String agentId = chatCommandEntity.getAgentId();

        String userId = chatCommandEntity.getUserId();
        String sessionId = chatCommandEntity.getSessionId();
        // 判断会话 ID 是否为空直接报错 说明会话不存在
        if (StringUtils.isBlank(sessionId)) {
            throw new AgentException(ResponseCode.SESSION_NOT_FOUND);
        }

        // 校验文件引用归属，防止客户端伪造任意 URL 或引用他人文件
        validateChatFiles(chatCommandEntity);

        // 创建内容对象
        Content content = Content.builder()
                .role(USER_ROLE)
                .parts(buildParts(chatCommandEntity))
                .build();

        // 获取当前会话对应的运行器并执行（会话级工作区/记忆由 AgentRunnerService 装配）
        Runner runner = agentRunnerService.getRunner(agentId, userId, sessionId);
        return runner.runAsync(userId, sessionId, content, runConfig);
    }

    /**
     * 校验对话文件地址。
     * <p>只允许引用当前用户通过 agent_chat 业务上传的文件：
     * 上传路径为 /{biz}/{userId}/{yyyy/MM/dd}/{uuid}-{filename}，
     * 通过校验 URI path 前缀，避免客户端传入任意 URL（SSRF）或引用他人文件。</p>
     *
     * @param chatCommandEntity
     */
    private void validateChatFiles(ChatCommandEntity chatCommandEntity) {
        List<ChatCommandEntity.Content.File> files = chatCommandEntity.getFiles();
        if (CollectionUtils.isEmpty(files)) {
            return;
        }
        String requiredPathPrefix = String.format("/%s/%s/",
                FileUploadBizEnum.AGENT_CHAT.getValue(), chatCommandEntity.getUserId());
        for (ChatCommandEntity.Content.File file : files) {
            String fileUri = file.getFileUri();
            if (StringUtils.isBlank(fileUri) || StringUtils.isBlank(file.getMimeType())) {
                throw new AgentException(ResponseCode.PARAMS_ERROR, "文件地址和 MIME 类型不能为空");
            }
            String path;
            try {
                path = URI.create(fileUri).getPath();
            } catch (IllegalArgumentException e) {
                throw new AgentException(ResponseCode.PARAMS_ERROR, "非法的文件地址");
            }
            if (path == null || !path.startsWith(requiredPathPrefix)) {
                throw new AgentException(ResponseCode.PARAMS_ERROR, "非法的文件地址");
            }
        }
    }

    /**
     * 构建用户消息内容
     *
     * @param chatCommandEntity
     * @return
     */
    private List<Part> buildParts(ChatCommandEntity chatCommandEntity) {
        // 创建消息列表
        List<Part> parts = new ArrayList<>();
        // 添加文本消息
        List<ChatCommandEntity.Content.Text> texts = chatCommandEntity.getTexts();
        if (CollectionUtils.isNotEmpty(texts)) {
            for (ChatCommandEntity.Content.Text text : texts) {
                if (StringUtils.isNotBlank(text.getMessage())) {
                    parts.add(Part.fromText(text.getMessage()));
                }
            }
        }
        // 添加文件消息
        List<ChatCommandEntity.Content.File> files = chatCommandEntity.getFiles();
        if (CollectionUtils.isNotEmpty(files)) {
            for (ChatCommandEntity.Content.File file : files) {
                if (StringUtils.isNotBlank(file.getFileUri())) {
                    parts.add(Part.fromUri(file.getFileUri(), file.getMimeType()));
                }
            }
        }
        // 添加内联数据消息
        List<ChatCommandEntity.Content.InlineData> inlineDatas = chatCommandEntity.getInlineDatas();
        if (CollectionUtils.isNotEmpty(inlineDatas)) {
            for (ChatCommandEntity.Content.InlineData inlineData : inlineDatas) {
                if (ArrayUtils.isNotEmpty(inlineData.getBytes())) {
                    parts.add(Part.fromBytes(inlineData.getBytes(), inlineData.getMimeType()));
                }
            }
        }
        // 返回消息列表
        return parts;
    }
}
