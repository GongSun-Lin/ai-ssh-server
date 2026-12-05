package cn.csl.infrastructure.dao;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import cn.csl.infrastructure.dao.po.AdkSessionPO;
import cn.csl.infrastructure.dao.po.AdkSessionSummaryPO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @description 针对表【adk_session(ADK 会话表)】的数据库操作Mapper
 */
public interface AdkSessionMapper extends BaseMapper<AdkSessionPO> {

    /**
     * 按业务唯一键 (app_name, user_id, session_id) 查询会话。
     *
     * @param appName   ADK appName
     * @param userId    ADK userId
     * @param sessionId ADK Session.id
     * @return 会话 PO；不存在时返回 null
     */
    default AdkSessionPO selectByBusinessKey(String appName, String userId, String sessionId) {
        return this.selectOne(
                new LambdaQueryWrapper<AdkSessionPO>()
                        .eq(AdkSessionPO::getAppName, appName)
                        .eq(AdkSessionPO::getUserId, userId)
                        .eq(AdkSessionPO::getSessionId, sessionId)
        );
    }

    /**
     * 按业务唯一键查询会话并加行锁（SELECT ... FOR UPDATE）。
     *
     * <p>必须在事务内调用；appendEvent 的 state 读改写、event_seq 分配以及
     * deleteSession 的级联删除都依赖这把行锁。</p>
     *
     * @param appName   ADK appName
     * @param userId    ADK userId
     * @param sessionId ADK Session.id
     * @return 会话 PO；不存在时返回 null
     */
    default AdkSessionPO selectByBusinessKeyForUpdate(String appName, String userId, String sessionId) {
        return this.selectOne(
                new LambdaQueryWrapper<AdkSessionPO>()
                        .eq(AdkSessionPO::getAppName, appName)
                        .eq(AdkSessionPO::getUserId, userId)
                        .eq(AdkSessionPO::getSessionId, sessionId)
                        .last("for update")
        );
    }

    /**
     * 查询某个用户下的全部会话，按最后更新时间、sessionId 升序排列。
     *
     * @param appName ADK appName
     * @param userId  ADK userId
     * @return 会话列表；无数据时返回空列表
     */
    default List<AdkSessionPO> selectByUser(String appName, String userId) {
        return this.selectList(
                new LambdaQueryWrapper<AdkSessionPO>()
                        .eq(AdkSessionPO::getAppName, appName)
                        .eq(AdkSessionPO::getUserId, userId)
                        .orderByAsc(AdkSessionPO::getLastUpdateTimeMs)
                        .orderByAsc(AdkSessionPO::getSessionId)
        );
    }

    /**
     * 回写会话级 state、lastUpdateTime、nextEventSeq，并把 version 加 1。
     *
     * @param sessionPO 至少包含 id 以及待更新的 state/lastUpdateTimeMs/nextEventSeq
     * @return 受影响行数
     */
    default int updateState(AdkSessionPO sessionPO) {
        return this.update(null,
                new LambdaUpdateWrapper<AdkSessionPO>()
                        .eq(AdkSessionPO::getId, sessionPO.getId())
                        .set(AdkSessionPO::getState, sessionPO.getState())
                        .set(AdkSessionPO::getLastUpdateTimeMs, sessionPO.getLastUpdateTimeMs())
                        .set(AdkSessionPO::getNextEventSeq, sessionPO.getNextEventSeq())
                        .setSql("version = version + 1")
        );
    }

    /**
     * 用户主动修改标题（source=3），version 加 1。
     *
     * @param appName     ADK appName
     * @param userId      ADK userId
     * @param sessionId   ADK Session.id
     * @param title       新标题
     * @param titleSource 标题来源
     * @return 受影响行数；会话不存在时为 0
     */
    default int updateTitle(String appName, String userId, String sessionId,
                            String title, int titleSource) {
        return this.update(null,
                new LambdaUpdateWrapper<AdkSessionPO>()
                        .eq(AdkSessionPO::getAppName, appName)
                        .eq(AdkSessionPO::getUserId, userId)
                        .eq(AdkSessionPO::getSessionId, sessionId)
                        .set(AdkSessionPO::getTitle, title)
                        .set(AdkSessionPO::getTitleSource, titleSource)
                        .setSql("version = version + 1")
        );
    }

    /**
     * 自动标题：只在标题为空时写入，避免覆盖用户标题或首条消息标题。
     *
     * @param id          会话主键
     * @param title       自动生成的标题
     * @param titleSource 标题来源
     * @return 受影响行数；标题已存在时为 0
     */
    default int updateTitleIfAbsent(Long id, String title, int titleSource) {
        return this.update(null,
                new LambdaUpdateWrapper<AdkSessionPO>()
                        .eq(AdkSessionPO::getId, id)
                        .and(w -> w.isNull(AdkSessionPO::getTitle)
                                .or()
                                .eq(AdkSessionPO::getTitle, ""))
                        .set(AdkSessionPO::getTitle, title)
                        .set(AdkSessionPO::getTitleSource, titleSource)
                        .setSql("version = version + 1")
        );
    }

    /**
     * 按主键物理删除会话。
     *
     * @param id 会话主键
     * @return 受影响行数
     */
    default int deleteByPrimaryKey(Long id) {
        return this.deleteById(id);
    }

    // ------------------------------------------------------------------
    // 会话列表查询
    // ------------------------------------------------------------------

    /**
     * 统计某个用户的会话数，keyword 非空时按标题模糊匹配。
     *
     * @param appName ADK appName
     * @param userId  ADK userId
     * @param keyword 标题关键字，可为 null
     * @return 会话总数
     */
    default long countByUser(String appName, String userId, String keyword) {
        return this.selectCount(
                new LambdaQueryWrapper<AdkSessionPO>()
                        .eq(AdkSessionPO::getAppName, appName)
                        .eq(AdkSessionPO::getUserId, userId)
                        .like(keyword != null && !keyword.isEmpty(), AdkSessionPO::getTitle, keyword)
        );
    }

    /**
     * 会话列表分页查询（adk_session 关联子查询 adk_event，多表查询），SQL 见 AdkSessionMapper.xml。
     *
     * @param appName  ADK appName
     * @param userId   ADK userId
     * @param keyword  标题关键字，可为 null
     * @param offset   偏移量
     * @param pageSize 每页条数
     * @return 会话摘要列表
     */
    List<AdkSessionSummaryPO> selectSummaryPage(@Param("appName") String appName,
                                                @Param("userId") String userId,
                                                @Param("keyword") String keyword,
                                                @Param("offset") int offset,
                                                @Param("pageSize") int pageSize);
}
