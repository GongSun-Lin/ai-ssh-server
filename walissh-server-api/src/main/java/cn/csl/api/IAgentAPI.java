package cn.csl.api;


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
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;

import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/8/22 22:36
 * @Description: 智能体服务接口
 */
public interface IAgentAPI {
    /**
     * 查询智能体配置列表
     * @return
     */
    BaseResponse<List<AiAgentConfigResponse>> queryAiAgentConfigList();

    /**
     * 创建会话
     * @param createSessionRequest
     * @return
     */
    BaseResponse<CreateSessionResponse> createSession(CreateSessionRequest createSessionRequest);
    /**
     * 对话请求
     * @param chatRequest
     * @return
     */
    BaseResponse<ChatResponse> chat(ChatRequest chatRequest);
    /**
     * 流式对话请求
     * @param chatRequest
     * @return
     */
    ResponseBodyEmitter chatStream(ChatRequest chatRequest);

    /**
     * 查询会话详情
     */
    BaseResponse<SessionDetailResponse> getSessionDetail(SessionDetailRequest request);

    /**
     * 分页查询历史会话
     */
    BaseResponse<SessionListResponse> listSessions(SessionListRequest request);

    /**
     * 删除会话
     */
    BaseResponse<SessionDeleteResponse> deleteSession(SessionDeleteRequest request);

    /**
     * 修改会话标题
     */
    BaseResponse<SessionTitleUpdateResponse> updateSessionTitle(SessionTitleUpdateRequest request);
}
