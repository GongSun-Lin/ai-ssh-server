package cn.csl.infrastructure.dao;

import cn.csl.infrastructure.dao.po.SshConnectionConfigPO;
import cn.csl.infrastructure.dao.po.SshConnectionPO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * @author 陈世流
 * @description 针对表【ssh_connection(SSH连接配置表)】的数据库操作Mapper
 * @createDate 2026-12-05 22:16:21
 * @Entity cn.csl.infrastructure.dao.po.SshConnectionPO
 */
public interface SshConnectionMapper extends BaseMapper<SshConnectionPO> {

    /**
     * 根据连接ID删除SSH连接配置
     *
     * @param connectionId 连接ID
     */
    default void deleteByConnectionId(@Param("connectionId") String connectionId) {
        this.delete(new LambdaQueryWrapper<SshConnectionPO>()
                .eq(SshConnectionPO::getConnectionId, connectionId));
    }

    /**
     * 根据连接ID查询SSH连接配置
     *
     * @param connectionId 连接唯一标识
     * @return 连接配置对象
     */
    default SshConnectionPO queryByConnectionId(@Param("connectionId") String connectionId) {
        return this.selectOne(
                new LambdaQueryWrapper<SshConnectionPO>()
                        .eq(SshConnectionPO::getConnectionId, connectionId)
        );
    }

    /**
     * 根据用户ID查询SSH连接配置列表
     *
     * @param userId 用户ID
     * @return 连接配置列表
     */
    default List<SshConnectionPO> queryListByUserId(@Param("userId") String userId) {
        return this.selectList(
                new LambdaQueryWrapper<SshConnectionPO>()
                        .eq(SshConnectionPO::getUserId, userId)
        );
    }
}




