package cn.csl.infrastructure.dao;

import cn.csl.infrastructure.dao.po.AdkUserStatePO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * @description 针对表【adk_user_state(ADK 用户级全局状态)】的数据库操作Mapper
 */
public interface AdkUserStateMapper {

    /**
     * 确保状态行存在。先 seed 再 FOR UPDATE，避免 MySQL 对缺失键加 gap lock。
     */
    @Insert("""
            insert into adk_user_state (app_name, user_id, state, version, create_time, update_time)
            values (#{appName}, #{userId}, '{}', 0, #{now}, #{now})
            on duplicate key update app_name = app_name
            """)
    int insertIfAbsent(@Param("appName") String appName,
                       @Param("userId") String userId,
                       @Param("now") LocalDateTime now);

    @Select("""
            select app_name, user_id, state, version, create_time, update_time
            from adk_user_state
            where app_name = #{appName} and user_id = #{userId}
            """)
    AdkUserStatePO selectByUser(@Param("appName") String appName,
                                @Param("userId") String userId);

    @Select("""
            select app_name, user_id, state, version, create_time, update_time
            from adk_user_state
            where app_name = #{appName} and user_id = #{userId}
            for update
            """)
    AdkUserStatePO selectByUserForUpdate(@Param("appName") String appName,
                                         @Param("userId") String userId);

    @Update("""
            update adk_user_state
               set state = #{state},
                   version = version + 1,
                   update_time = #{now}
             where app_name = #{appName} and user_id = #{userId}
            """)
    int updateState(@Param("appName") String appName,
                    @Param("userId") String userId,
                    @Param("state") String state,
                    @Param("now") LocalDateTime now);
}
