package cn.csl.infrastructure.dao;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import cn.csl.infrastructure.dao.po.AdkAppStatePO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * @description 针对表【adk_app_state(ADK 应用级全局状态)】的数据库操作Mapper
 */
public interface AdkAppStateMapper extends BaseMapper<AdkAppStatePO> {

    /**
     * 确保状态行存在。SQL 见 AdkAppStateMapper.xml。
     *
     * <p>必须用 INSERT ... ON DUPLICATE KEY UPDATE 的空更新：已存在的行会直接持有排他锁，
     * 避免普通 INSERT 冲突时只加共享锁，随后 SELECT ... FOR UPDATE 升级锁时与并发事务互相死锁。</p>
     *
     * @param appName ADK appName
     * @param now     当前时间，用于 create_time/update_time
     * @return 插入或空更新影响的行数；调用方不依赖该返回值
     */
    int insertIfAbsent(@Param("appName") String appName,
                       @Param("now") LocalDateTime now);

    /**
     * 按 appName 查询应用级全局状态。
     *
     * @param appName ADK appName
     * @return 状态 PO；不存在时返回 null
     */
    default AdkAppStatePO selectByApp(String appName) {
        return this.selectOne(
                new LambdaQueryWrapper<AdkAppStatePO>()
                        .eq(AdkAppStatePO::getAppName, appName)
        );
    }

    /**
     * 按 appName 查询应用级全局状态并加行锁（SELECT ... FOR UPDATE）。
     *
     * <p>必须在事务内调用；调用前需先 {@link #insertIfAbsent} 保证行存在，
     * 避免对缺失键加 gap lock。</p>
     *
     * @param appName ADK appName
     * @return 状态 PO；行不存在时返回 null
     */
    default AdkAppStatePO selectByAppForUpdate(String appName) {
        return this.selectOne(
                new LambdaQueryWrapper<AdkAppStatePO>()
                        .eq(AdkAppStatePO::getAppName, appName)
                        .last("for update")
        );
    }

    /**
     * 回写应用级 state、update_time，并把 version 加 1。
     *
     * @param appName ADK appName
     * @param state   最新 state JSON
     * @param now     当前时间
     * @return 受影响行数
     */
    default int updateState(String appName, String state, LocalDateTime now) {
        return this.update(null,
                new LambdaUpdateWrapper<AdkAppStatePO>()
                        .eq(AdkAppStatePO::getAppName, appName)
                        .set(AdkAppStatePO::getState, state)
                        .set(AdkAppStatePO::getUpdateTime, now)
                        .setSql("version = version + 1")
        );
    }
}
