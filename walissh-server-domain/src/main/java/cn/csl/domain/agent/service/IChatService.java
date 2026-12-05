package cn.csl.domain.agent.service;

import cn.csl.domain.agent.model.entity.ChatCommandEntity;
import cn.csl.domain.agent.model.valobj.AgentSessionDetailVO;
import cn.csl.domain.agent.model.valobj.AgentSessionPageVO;
import cn.csl.domain.agent.model.valobj.AgentStreamEvent;
import io.reactivex.rxjava3.core.Flowable;

import java.util.List;

/**
 * 对话接口
 */
public interface IChatService {

    /**
     * 创建会话（标题由首条用户消息自动生成）
     */
    String createSession(String agentId, String userId);

    /**
     * 创建会话，可指定标题；标题为空时由首条用户消息自动生成。
     */
    String createSession(String agentId, String userId, String title);

    /**
     * 处理消息
     */
    List<String> handleMessage(ChatCommandEntity chatCommandEntity);

    /**
     * 处理消息流
     */
    Flowable<AgentStreamEvent> handleMessageStream(ChatCommandEntity chatCommandEntity);

    /**
     * 查询会话详情（含消息列表）
     */
    AgentSessionDetailVO getSessionDetail(String agentId, String userId, String sessionId);

    /**
     * 分页查询历史会话
     */
    AgentSessionPageVO listSessions(String agentId, String userId, String keyword, int page, int pageSize);

    /**
     * 删除会话
     */
    boolean deleteSession(String agentId, String userId, String sessionId);

    /**
     * 修改会话标题
     */
    void updateSessionTitle(String agentId, String userId, String sessionId, String title);
}
