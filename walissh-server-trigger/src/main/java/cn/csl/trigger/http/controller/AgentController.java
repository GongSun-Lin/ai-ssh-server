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
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.enums.AgentEventType;
import cn.csl.domain.agent.service.IAgentService;
import cn.csl.domain.agent.service.IChatService;
import cn.csl.trigger.http.context.UserContext;
import cn.csl.trigger.http.converter.AgentApiConverter;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.ThrowUtils;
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

import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/11/30 15:31
 * @Description: 智能体控制层
 */
@RestController
@RequestMapping("/agent/v1")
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
        String userId = currentUserId();
        log.info("智能体对话流 agentId:{} userId:{},message:{},sessionId:{},fileCount:{}",
                chatRequest.getAgentId(), userId, chatRequest.getMessage(), chatRequest.getSessionId(),
                chatRequest.getFiles() == null ? 0 : chatRequest.getFiles().size());
        SseEmitter emitter = new SseEmitter(3 * 60 * 1000L);
        ChatCommandEntity chatCommand = agentApiConverter.toChatCommand(chatRequest);
        chatCommand.setUserId(userId);

        chatService.handleMessageStream(chatCommand)
                .subscribe(event -> {
                    try {
                        emitter.send(SseEmitter.event()
                                .name(toSseEventName(event.getType()))
                                .id(event.getId())
                                .data(event));
                    } catch (Exception e) {
                        log.error("流式对话发送失败", e);
                        emitter.completeWithError(e);
                    }
                }, emitter::completeWithError, emitter::complete);
        return emitter;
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
        Long userId = UserContext.getUserId();
        ThrowUtils.throwIf(userId == null, ResponseCode.NOT_LOGIN_ERROR);
        return String.valueOf(userId);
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
        };
    }
}
