package cn.csl.trigger.http.converter;

import cn.csl.api.dto.request.agent.AiAgentConfigResponse;
import cn.csl.api.dto.request.agent.ChatRequest;
import cn.csl.api.dto.request.agent.CreateSessionRequest;
import cn.csl.api.dto.response.agent.ChatResponse;
import cn.csl.api.dto.response.agent.CreateSessionResponse;
import cn.csl.api.dto.response.agent.SessionDeleteResponse;
import cn.csl.api.dto.response.agent.SessionDetailResponse;
import cn.csl.api.dto.response.agent.SessionListItemResponse;
import cn.csl.api.dto.response.agent.SessionListResponse;
import cn.csl.api.dto.response.agent.SessionMessageResponse;
import cn.csl.api.dto.response.agent.SessionTitleUpdateResponse;
import cn.csl.domain.agent.model.entity.ChatCommandEntity;
import cn.csl.domain.agent.model.valobj.AgentSessionDetailVO;
import cn.csl.domain.agent.model.valobj.AgentSessionMessageVO;
import cn.csl.domain.agent.model.valobj.AgentSessionPageVO;
import cn.csl.domain.agent.model.valobj.AgentSessionSummaryVO;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

/**
 * 智能体 API 对象 ↔ 领域对象转换器。
 * <p>只存在于 trigger 层：入参 Request → 领域命令，领域对象 → 出参 VO。</p>
 */
@Mapper(componentModel = "spring")
public interface AgentApiConverter {

    // ==================== Request → 领域命令 ====================

    /**
     * 创建会话请求 → 会话命令。
     * <p>会话创建只需要 agentId、userId，其余对话内容字段忽略。</p>
     */
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "sessionId", ignore = true)
    @Mapping(target = "texts", ignore = true)
    @Mapping(target = "files", ignore = true)
    @Mapping(target = "inlineDatas", ignore = true)
    ChatCommandEntity toSessionCommand(CreateSessionRequest request);

    /**
     * 对话请求 → 对话命令。
     * <p>message 转为领域侧的文本内容列表；文件只传引用（fileUri + mimeType），
     * 内联数据不由该接口传递。</p>
     */
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "texts", source = "message")
    @Mapping(target = "files", source = "files")
    @Mapping(target = "inlineDatas", ignore = true)
    ChatCommandEntity toChatCommand(ChatRequest request);

    /**
     * 对话文件 → 领域文件内容。
     */
    ChatCommandEntity.Content.File toContentFile(ChatRequest.FileInput fileInput);

    /**
     * 对话文件列表 → 领域文件内容列表。
     */
    List<ChatCommandEntity.Content.File> toContentFiles(List<ChatRequest.FileInput> fileInputs);

    /**
     * 单条文本消息 → 领域文本内容列表。
     */
    default List<ChatCommandEntity.Content.Text> toTexts(String message) {
        if (message == null || message.isBlank()) {
            return List.of();
        }
        return List.of(new ChatCommandEntity.Content.Text(message));
    }

    // ==================== 领域对象 → 出参 VO ====================

    /**
     * 领域智能体配置 → 智能体配置响应对象。
     */
    AiAgentConfigResponse toAiAgentConfigResponse(AiAgentConfigTableVO.Agent agent);

    /**
     * 领域智能体配置列表 → 智能体配置响应对象列表。
     */
    List<AiAgentConfigResponse> toAiAgentConfigResponseList(List<AiAgentConfigTableVO.Agent> agents);

    /**
     * 会话 ID → 创建会话响应对象。
     */
    default CreateSessionResponse toCreateSessionResponse(String sessionId) {
        return toCreateSessionResponse(sessionId, null);
    }

    default CreateSessionResponse toCreateSessionResponse(String sessionId, String title) {
        if (sessionId == null) {
            return null;
        }
        CreateSessionResponse response = new CreateSessionResponse();
        response.setSessionId(sessionId);
        response.setTitle(title);
        return response;
    }

    /**
     * 领域对话结果列表 → 对话响应对象。
     * <p>领域按事件流返回多段内容，这里按顺序拼接为完整文本。</p>
     */
    default ChatResponse toChatResponse(List<String> outputs) {
        if (outputs == null) {
            return null;
        }
        ChatResponse response = new ChatResponse();
        response.setContent(String.join("", outputs));
        return response;
    }

    /**
     * 单段对话内容 → 对话响应对象。
     */
    default ChatResponse toChatResponse(String content) {
        if (content == null) {
            return null;
        }
        ChatResponse response = new ChatResponse();
        response.setContent(content);
        return response;
    }

    // ==================== 会话查询/标题 ====================

    SessionDetailResponse toSessionDetailResponse(AgentSessionDetailVO vo);

    List<SessionMessageResponse> toSessionMessageResponseList(List<AgentSessionMessageVO> messages);

    SessionListItemResponse toSessionListItemResponse(AgentSessionSummaryVO vo);

    List<SessionListItemResponse> toSessionListItemResponseList(List<AgentSessionSummaryVO> records);

    SessionListResponse toSessionListResponse(AgentSessionPageVO vo);

    default SessionDeleteResponse toSessionDeleteResponse(String sessionId) {
        return new SessionDeleteResponse(sessionId, true);
    }

    default SessionTitleUpdateResponse toSessionTitleUpdateResponse(String sessionId, String title) {
        return new SessionTitleUpdateResponse(sessionId, title);
    }
}
