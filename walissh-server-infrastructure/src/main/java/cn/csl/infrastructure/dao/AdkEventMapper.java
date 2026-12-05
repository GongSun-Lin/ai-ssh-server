package cn.csl.infrastructure.dao;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import cn.csl.infrastructure.dao.po.AdkEventPO;

import java.util.List;

/**
 * @description 针对表【adk_event(ADK 事件表)】的数据库操作Mapper
 */
public interface AdkEventMapper extends BaseMapper<AdkEventPO> {

    /**
     * 按 eventId 查询事件 JSON，用于 appendEvent 的幂等判断。
     *
     * @param appName   ADK appName
     * @param userId    ADK userId
     * @param sessionId ADK Session.id
     * @param eventId   ADK Event.id
     * @return 落库的事件 JSON；不存在时返回 null
     */
    default String selectEventJsonByEventId(String appName, String userId,
                                            String sessionId, String eventId) {
        AdkEventPO eventPO = this.selectOne(
                new LambdaQueryWrapper<AdkEventPO>()
                        .select(AdkEventPO::getEventJson)
                        .eq(AdkEventPO::getAppName, appName)
                        .eq(AdkEventPO::getUserId, userId)
                        .eq(AdkEventPO::getSessionId, sessionId)
                        .eq(AdkEventPO::getEventId, eventId)
        );
        return eventPO == null ? null : eventPO.getEventJson();
    }

    /**
     * 查询会话内全部事件，按时间、事件序号升序排列。
     *
     * @param appName   ADK appName
     * @param userId    ADK userId
     * @param sessionId ADK Session.id
     * @return 事件列表；无数据时返回空列表
     */
    default List<AdkEventPO> selectAllAsc(String appName, String userId, String sessionId) {
        return this.selectList(
                new LambdaQueryWrapper<AdkEventPO>()
                        .eq(AdkEventPO::getAppName, appName)
                        .eq(AdkEventPO::getUserId, userId)
                        .eq(AdkEventPO::getSessionId, sessionId)
                        .orderByAsc(AdkEventPO::getEventTimestampMs)
                        .orderByAsc(AdkEventPO::getEventSeq)
        );
    }

    /**
     * 查询会话内全部事件，按时间、事件序号降序排列。
     *
     * @param appName   ADK appName
     * @param userId    ADK userId
     * @param sessionId ADK Session.id
     * @return 事件列表；无数据时返回空列表
     */
    default List<AdkEventPO> selectRecent(String appName, String userId, String sessionId) {
        return this.selectList(
                new LambdaQueryWrapper<AdkEventPO>()
                        .eq(AdkEventPO::getAppName, appName)
                        .eq(AdkEventPO::getUserId, userId)
                        .eq(AdkEventPO::getSessionId, sessionId)
                        .orderByDesc(AdkEventPO::getEventTimestampMs)
                        .orderByDesc(AdkEventPO::getEventSeq)
        );
    }

    /**
     * 查询会话内最近 limit 条事件，按时间、事件序号降序排列。
     *
     * @param appName   ADK appName
     * @param userId    ADK userId
     * @param sessionId ADK Session.id
     * @param limit     最大返回条数
     * @return 事件列表；无数据时返回空列表
     */
    default List<AdkEventPO> selectRecentWithLimit(String appName, String userId,
                                                   String sessionId, int limit) {
        return this.selectList(
                new LambdaQueryWrapper<AdkEventPO>()
                        .eq(AdkEventPO::getAppName, appName)
                        .eq(AdkEventPO::getUserId, userId)
                        .eq(AdkEventPO::getSessionId, sessionId)
                        .orderByDesc(AdkEventPO::getEventTimestampMs)
                        .orderByDesc(AdkEventPO::getEventSeq)
                        .last("limit " + limit)
        );
    }

    /**
     * 查询指定时间点之后的事件，按时间、事件序号降序排列。
     *
     * @param appName          ADK appName
     * @param userId           ADK userId
     * @param sessionId        ADK Session.id
     * @param afterTimestampMs 起始时间（epoch 毫秒，包含该时刻）
     * @return 事件列表；无数据时返回空列表
     */
    default List<AdkEventPO> selectRecentAfter(String appName, String userId,
                                               String sessionId, long afterTimestampMs) {
        return this.selectList(
                new LambdaQueryWrapper<AdkEventPO>()
                        .eq(AdkEventPO::getAppName, appName)
                        .eq(AdkEventPO::getUserId, userId)
                        .eq(AdkEventPO::getSessionId, sessionId)
                        .ge(AdkEventPO::getEventTimestampMs, afterTimestampMs)
                        .orderByDesc(AdkEventPO::getEventTimestampMs)
                        .orderByDesc(AdkEventPO::getEventSeq)
        );
    }

    /**
     * 查询指定时间点之后最近 limit 条事件，按时间、事件序号降序排列。
     *
     * @param appName          ADK appName
     * @param userId           ADK userId
     * @param sessionId        ADK Session.id
     * @param afterTimestampMs 起始时间（epoch 毫秒，包含该时刻）
     * @param limit            最大返回条数
     * @return 事件列表；无数据时返回空列表
     */
    default List<AdkEventPO> selectRecentAfterWithLimit(String appName, String userId,
                                                        String sessionId, long afterTimestampMs, int limit) {
        return this.selectList(
                new LambdaQueryWrapper<AdkEventPO>()
                        .eq(AdkEventPO::getAppName, appName)
                        .eq(AdkEventPO::getUserId, userId)
                        .eq(AdkEventPO::getSessionId, sessionId)
                        .ge(AdkEventPO::getEventTimestampMs, afterTimestampMs)
                        .orderByDesc(AdkEventPO::getEventTimestampMs)
                        .orderByDesc(AdkEventPO::getEventSeq)
                        .last("limit " + limit)
        );
    }

    /**
     * 删除会话内的全部事件。
     *
     * @param appName   ADK appName
     * @param userId    ADK userId
     * @param sessionId ADK Session.id
     * @return 受影响行数
     */
    default int deleteBySession(String appName, String userId, String sessionId) {
        return this.delete(
                new LambdaQueryWrapper<AdkEventPO>()
                        .eq(AdkEventPO::getAppName, appName)
                        .eq(AdkEventPO::getUserId, userId)
                        .eq(AdkEventPO::getSessionId, sessionId)
        );
    }
}
