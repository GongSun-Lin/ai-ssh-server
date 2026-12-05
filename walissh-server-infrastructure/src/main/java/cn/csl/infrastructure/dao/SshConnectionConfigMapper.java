package cn.csl.infrastructure.dao;

import cn.csl.infrastructure.dao.po.SshConnectionConfigPO;
import cn.csl.infrastructure.dao.po.SshConnectionPO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * @author Administrator
 * @description 针对表【ssh_connection_config(SSH连接高级配置表)】的数据库操作Mapper
 * @createDate 2026-12-05 22:19:01
 * @Entity cn.csl.infrastructure.dao.po.SshConnectionConfigPO
 */
public interface SshConnectionConfigMapper extends BaseMapper<SshConnectionConfigPO> {

    /**
     * 根据连接ID查询SSH连接配置
     *
     * @param connectionId 连接ID
     * @return SshConnectionConfigPO
     */
    default SshConnectionConfigPO queryByConnectionId(String connectionId) {
        return this.selectOne(
                new LambdaQueryWrapper<SshConnectionConfigPO>()
                        .eq(SshConnectionConfigPO::getConnectionId, connectionId)
        );
    }
}




