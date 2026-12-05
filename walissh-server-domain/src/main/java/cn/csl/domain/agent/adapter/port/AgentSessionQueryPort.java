package cn.csl.domain.agent.adapter.port;

import cn.csl.domain.agent.model.valobj.AgentSessionDetailVO;
import cn.csl.domain.agent.model.valobj.AgentSessionPageVO;

/**
 * 会话查询/标题/删除端口。
 *
 * <p>ADK 的 {@code BaseSessionService} 只暴露 Session/Event，不带标题；
 * 面向 UI 的会话列表、详情、标题、删除走这个端口。</p>
 */
public interface AgentSessionQueryPort {

    /**
     * 分页查询会话列表。
     * @param appName
     * @param userId
     * @param keyword
     * @param page
     * @param pageSize
     * @return
     */
    AgentSessionPageVO pageSessions(String appName, String userId, String keyword, int page, int pageSize);

    /**
     * 根据会话 ID 获取会话详情。
     * @param appName
     * @param userId
     * @param sessionId
     * @return
     */
    AgentSessionDetailVO getSessionDetail(String appName, String userId, String sessionId);

    /**
     * 用户主动修改标题。
     *
     * @return true 表示会话存在且更新成功
     */
    boolean updateTitle(String appName, String userId, String sessionId, String title);

    /**
     * @return true 表示会话存在并已删除
     */
    boolean deleteSession(String appName, String userId, String sessionId);
}
