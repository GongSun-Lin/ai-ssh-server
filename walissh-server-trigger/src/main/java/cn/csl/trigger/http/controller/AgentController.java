package cn.csl.trigger.http.controller;

import cn.csl.api.IAgentAPI;
import cn.csl.api.dto.request.agent.AiAgentConfigResponse;
import cn.csl.api.dto.request.agent.ChatRequest;
import cn.csl.api.dto.request.agent.CreateSessionRequest;
import cn.csl.api.dto.request.agent.SessionDeleteRequest;
import cn.csl.api.dto.request.agent.SessionDetailRequest;
import cn.csl.api.dto.request.agent.SessionListRequest;
import cn.csl.api.dto.request.agent.SessionTitleUpdateRequest;
import cn.csl.api.dto.response.agent.ChatResponse;
import cn.csl.api.dto.response.agent.CreateSessionResponse;
import cn.csl.api.dto.response.agent.SessionDeleteResponse;
import cn.csl.api.dto.response.agent.SessionDetailResponse;
import cn.csl.api.dto.response.agent.SessionListResponse;
import cn.csl.api.dto.response.agent.SessionTitleUpdateResponse;
import cn.csl.api.response.BaseResponse;
import cn.csl.api.response.ResultUtils;
import cn.csl.domain.agent.model.entity.ChatCommandEntity;
import cn.csl.domain.agent.model.valobj.AgentSessionDetailVO;
import cn.csl.domain.agent.model.valobj.AgentSessionPageVO;
import cn.csl.domain.agent.model.valobj.AgentStreamEvent;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.enums.AgentEventType;
import cn.csl.domain.agent.service.IAgentService;
import cn.csl.domain.agent.service.IChatService;
import cn.csl.domain.agent.service.armory.matter.tools.SshExecuteAdkTool;
import cn.csl.trigger.http.context.UserContext;
import cn.csl.trigger.http.converter.AgentApiConverter;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.ThrowUtils;
import io.reactivex.rxjava3.core.Flowable;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * @Author 陈世流
 * @Date 2026/11/30 15:31
 * @Description: 智能体控制层
 */
@RestController
@RequestMapping("/v1/agent")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "AgentController", description = "智能体管理相关接口")
public class AgentController implements IAgentAPI {
    private final IAgentService agentService;
    private final IChatService chatService;
    private final AgentApiConverter agentApiConverter;

    /**
     * 查询智能体配置列表
     */
    @GetMapping(value = "query_ai_agent_config_list")
    @Override
    @Operation(summary = "查询智能体配置列表", description = "查询智能体配置列表接口")
    public BaseResponse<List<AiAgentConfigResponse>> queryAiAgentConfigList() {
        List<AiAgentConfigTableVO.Agent> agents = agentService.queryAiAgentConfigList();
        return ResultUtils.success(agentApiConverter.toAiAgentConfigResponseList(agents));
    }

    /**
     * 创建会话
     */
    @Override
    @PostMapping(value = "create_session")
    @Operation(summary = "创建会话", description = "创建会话接口")
    public BaseResponse<CreateSessionResponse> createSession(@RequestBody CreateSessionRequest createSessionRequest) {
        String userId = currentUserId();
        String title = StringUtils.trimToNull(createSessionRequest.getTitle());
        log.info("创建会话 agentId:{} userId:{} title:{}",
                createSessionRequest.getAgentId(), userId, title);
        String session = chatService.createSession(createSessionRequest.getAgentId(), userId, title);
        return ResultUtils.success(agentApiConverter.toCreateSessionResponse(session, title));
    }

    /**
     * 对话请求
     */
    @Override
    @PostMapping(value = "chat")
    @Operation(summary = "对话请求", description = "对话请求接口")
    public BaseResponse<ChatResponse> chat(@RequestBody @Valid ChatRequest chatRequest) {
        String userId = currentUserId();
        log.info("智能体对话 agentId:{} userId:{},message:{},sessionId:{},fileCount:{}",
                chatRequest.getAgentId(), userId, chatRequest.getMessage(), chatRequest.getSessionId(),
                chatRequest.getFiles() == null ? 0 : chatRequest.getFiles().size());
        ChatCommandEntity chatCommand = agentApiConverter.toChatCommand(chatRequest);
        chatCommand.setUserId(userId);
        List<String> contents = chatService.handleMessage(chatCommand);
        return ResultUtils.success(agentApiConverter.toChatResponse(contents));
    }

    /**
     * 流式对话请求
     */
    @Override
    @PostMapping(value = "chat_stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "流式对话请求", description = "流式对话请求接口")
    public SseEmitter chatStream(@RequestBody @Valid ChatRequest chatRequest) {
        try {
            String userId = currentUserId();
            log.info("MVP 流式对话 agentId:{} userId:{},message:{},sessionId:{},fileCount:{}",
                    chatRequest.getAgentId(), userId, chatRequest.getMessage(), chatRequest.getSessionId(),
                    chatRequest.getFiles() == null ? 0 : chatRequest.getFiles().size());

            // 如果未指定 sessionId，先创建
            String sessionId = chatRequest.getSessionId();
            if (sessionId == null || sessionId.isEmpty()) {
                sessionId = chatService.createSession(chatRequest.getAgentId(), userId);
            }
            //  创建 SSE 发射器
            SseEmitter emitter = new SseEmitter(3 * 60 * 1000L);
            // 绑定终端会话到 ThreadLocal（核心！工具从这里取 terminalSessionId）
            String terminalSessionId = chatRequest.getTerminalSessionId();
            if (terminalSessionId != null && !terminalSessionId.isEmpty()) {
                SshExecuteAdkTool.setCurrentTerminalSession(terminalSessionId);
            }

            ChatCommandEntity chatCommand = agentApiConverter.toChatCommand(chatRequest);
            chatCommand.setUserId(userId);

            // 异步执行，避免阻塞 HTTP 线程
            String finalSessionId = sessionId;
            new Thread(() -> {
                ObjectMapper objectMapper = new ObjectMapper();
                // 心跳保活线程：AI 处理期间定期发送 SSE 注释行，防止浏览器/代理因长时间无数据而断开
                AtomicBoolean streaming = new AtomicBoolean(true);

                Thread heartbeatThread = new Thread(() -> {
                    try {
                        while (streaming.get()) {
                            Thread.sleep(15000);
                            try {
                                // SSE 注释行（以 ":" 开头），客户端会忽略，仅用于保活
                                emitter.send(SseEmitter.event().comment("heartbeat"));
                            } catch (Exception e) {
                                break;
                            }
                        }
                    } catch (InterruptedException e) {
                        // finally 中中断，正常退出
                        Thread.currentThread().interrupt();
                    }
                }, "sse-heartbeat-" + finalSessionId);
                heartbeatThread.setDaemon(true);
                heartbeatThread.start();

                StringBuilder textAccumulator = new StringBuilder();
                AtomicBoolean errorSent = new AtomicBoolean(false);
                try {
                    Flowable<AgentStreamEvent> events = chatService.handleMessageStream(chatCommand);

                    // 将领域事件逐个映射为前端约定的 JSON SSE 事件
                    events.blockingForEach(event -> {
                        try {
                            AgentEventType type = event.getType();
                            if (type == null) {
                                return;
                            }
                            switch (type) {
                                // AI 回答：下发增量 + 累计全文，前端直接用 fullText 覆盖展示
                                case TEXT,THOUGHT -> {
                                    String text = event.getText();
                                    if (StringUtils.isBlank(text)) {
                                        return;
                                    }
                                    textAccumulator.append(text);
                                    sendSse(emitter, objectMapper, toSseEventName(type), event.getId(),
                                            textPayload(text, textAccumulator.toString(), event.isPartial()));
                                }
                                // 工具调用：前端据此展示“正在执行”
                                case TOOL_CALL -> {
                                    Map<String, Object> payload = new HashMap<>();
                                    payload.put("event", "tool_call");
                                    payload.put("toolCallId", event.getToolCallId());
                                    payload.put("toolName", event.getToolName());
                                    payload.put("toolArgs", toJson(objectMapper, event.getToolArgs()));
                                    payload.put("status", "running");
                                    sendSse(emitter, objectMapper, toSseEventName(type), event.getId(), payload);
                                }
                                // 工具回包：内容是 AgentStreamEventConverter 截断后的预览
                                case TOOL_RESPONSE -> {
                                    Map<String, Object> payload = new HashMap<>();
                                    payload.put("event", "tool_result");
                                    payload.put("toolCallId", event.getToolCallId());
                                    payload.put("toolName", event.getToolName());
                                    payload.put("content", event.getToolResponse());
                                    payload.put("status", "success");
                                    sendSse(emitter, objectMapper, toSseEventName(type), event.getId(), payload);
                                }
                                // 错误：下发 error 后不再补 done
                                case ERROR -> {
                                    errorSent.set(true);
                                    Map<String, Object> payload = new HashMap<>();
                                    payload.put("event", "error");
                                    payload.put("content", StringUtils.defaultIfBlank(
                                            event.getErrorMessage(), "智能体执行失败"));
                                    payload.put("code", event.getErrorCode());
                                    sendSse(emitter, objectMapper, toSseEventName(type), event.getId(), payload);
                                }
                                // 图片/文件
                                case MULTIMODAL -> {
                                    Map<String, Object> payload = new HashMap<>();
                                    payload.put("event", "multimodal");
                                    payload.put("mimeType", event.getMimeType());
                                    payload.put("fileUri", event.getFileUri());
                                    sendSse(emitter, objectMapper, toSseEventName(type), event.getId(), payload);
                                }
                                // DONE 在流结束后统一补发；CODE/EMPTY/HEARTBEAT 无需下发
                                default -> {
                                }
                            }
                        } catch (Exception ex) {
                            log.warn("SSE 事件发送失败: type={}, id={}, message={}",
                                    event.getType(), event.getId(), ex.getMessage());
                        }
                    });

                    // 流正常结束：补发 done（携带累计全文），前端据此收尾气泡
                    if (!errorSent.get()) {
                        Map<String, Object> doneEvent = new HashMap<>();
                        doneEvent.put("event", "done");
                        doneEvent.put("content", textAccumulator.toString());
                        doneEvent.put("fullText", textAccumulator.toString());
                        sendSse(emitter, objectMapper, toSseEventName(AgentEventType.DONE), null, doneEvent);
                    }
                    emitter.complete();
                    log.info("流式对话完成 sessionId={}, textLength={}", finalSessionId, textAccumulator.length());
                } catch (Exception e) {
                    log.error("流式对话异常 sessionId={}", finalSessionId, e);
                    try {
                        Map<String, Object> errorEvent = new HashMap<>();
                        errorEvent.put("event", "error");
                        errorEvent.put("content", e.getMessage());
                        sendSse(emitter, objectMapper, toSseEventName(AgentEventType.ERROR), null, errorEvent);
                    } catch (Exception ignored) {
                        // 客户端已断开，忽略
                    }
                    emitter.completeWithError(e);
                } finally {
                    streaming.set(false);
                    heartbeatThread.interrupt();
                    // 清理 ThreadLocal 和会话级变量
                    SshExecuteAdkTool.clearCurrentTerminalSession();
                }
            }, "mvp-stream-" + sessionId).start();

            return emitter;
        } catch (Exception e) {
            log.error("MVP 流式对话初始化失败", e);
            SseEmitter emitter = new SseEmitter();
            emitter.completeWithError(e);
            return emitter;
        }
    }

    /**
     * 查询会话详情
     */
    @Override
    @PostMapping(value = "session/detail")
    @Operation(summary = "查询会话详情", description = "查询当前会话详情，包含消息列表")
    public BaseResponse<SessionDetailResponse> getSessionDetail(@RequestBody SessionDetailRequest request) {
        String userId = currentUserId();
        AgentSessionDetailVO detail = chatService.getSessionDetail(
                request.getAgentId(), userId, request.getSessionId());
        return ResultUtils.success(agentApiConverter.toSessionDetailResponse(detail));
    }

    /**
     * 获取历史会话列表
     */
    @Override
    @PostMapping(value = "session/list")
    @Operation(summary = "获取历史会话列表", description = "分页查询当前用户的历史会话")
    public BaseResponse<SessionListResponse> listSessions(@RequestBody SessionListRequest request) {
        String userId = currentUserId();
        AgentSessionPageVO page = chatService.listSessions(
                request.getAgentId(), userId, request.getKeyword(),
                request.getPage(), request.getPageSize());
        return ResultUtils.success(agentApiConverter.toSessionListResponse(page));
    }

    /**
     * 删除会话
     */
    @Override
    @PostMapping(value = "session/delete")
    @Operation(summary = "删除会话", description = "删除会话及其事件")
    public BaseResponse<SessionDeleteResponse> deleteSession(@RequestBody SessionDeleteRequest request) {
        String userId = currentUserId();
        chatService.deleteSession(request.getAgentId(), userId, request.getSessionId());
        return ResultUtils.success(agentApiConverter.toSessionDeleteResponse(request.getSessionId()));
    }

    /**
     * 修改会话标题
     */
    @Override
    @PostMapping(value = "session/title")
    @Operation(summary = "修改会话标题", description = "修改当前用户某个会话的标题")
    public BaseResponse<SessionTitleUpdateResponse> updateSessionTitle(@RequestBody SessionTitleUpdateRequest request) {
        String userId = currentUserId();
        String title = StringUtils.trimToNull(request.getTitle());
        chatService.updateSessionTitle(request.getAgentId(), userId, request.getSessionId(), title);
        return ResultUtils.success(agentApiConverter.toSessionTitleUpdateResponse(
                request.getSessionId(), title));
    }

    private String currentUserId() {
//        Long userId = UserContext.getUserId();
//        ThrowUtils.throwIf(userId == null, ResponseCode.NOT_LOGIN_ERROR);
        return String.valueOf("default");
    }

    /**
     * 发送一条命名 SSE 事件，data 为前端约定的 JSON 协议。
     */
    private void sendSse(SseEmitter emitter, ObjectMapper objectMapper,
                         String eventName, String eventId, Map<String, Object> payload) throws Exception {
        SseEmitter.SseEventBuilder builder = SseEmitter.event().name(eventName);
        if (StringUtils.isNotBlank(eventId)) {
            builder.id(eventId);
        }
        builder.data(objectMapper.writeValueAsString(payload));
        emitter.send(builder);
    }

    /**
     * 文本事件载荷：content 为本段增量，fullText 为累计全文
     */
    private Map<String, Object> textPayload(String content, String fullText, boolean partial) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event", "text");
        payload.put("content", content);
        payload.put("fullText", fullText);
        payload.put("partial", partial);
        return payload;
    }

    private String toJson(ObjectMapper objectMapper, Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            log.warn("JSON 序列化失败: {}", e.getMessage());
            return String.valueOf(value);
        }
    }

    private String toSseEventName(AgentEventType type) {
        return switch (type) {
            case TEXT -> "message";
            case THOUGHT -> "thought";
            case TOOL_CALL -> "tool_call";
            case TOOL_RESPONSE -> "tool_response";
            case MULTIMODAL -> "multimodal";
            case CODE -> "code";
            case ERROR -> "error";
            case DONE -> "done";
            case EMPTY -> "empty";
            case HEARTBEAT -> "heartbeat";
        };
    }
}
