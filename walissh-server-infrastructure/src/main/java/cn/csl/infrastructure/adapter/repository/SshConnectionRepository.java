package cn.csl.infrastructure.adapter.repository;

import cn.csl.domain.ssh.adapter.repository.ISshConnectionRepository;
import cn.csl.domain.ssh.model.entity.SshConnectionConfigEntity;
import cn.csl.domain.ssh.model.entity.SshConnectionEntity;
import cn.csl.infrastructure.adapter.repository.convertor.SshConnectionConverter;
import cn.csl.infrastructure.dao.SshConnectionConfigMapper;
import cn.csl.infrastructure.dao.SshConnectionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/12/6 17:46
 * @Description: SSH连接仓储实现
 */
@Repository
@Slf4j
@RequiredArgsConstructor
public class SshConnectionRepository implements ISshConnectionRepository {
    private final SshConnectionMapper sshConnectionMapper;
    private final SshConnectionConfigMapper sshConnectionConfigMapper;
    private final SshConnectionConverter sshConnectionConverter;

    /**
     * 保存SSH连接配置
     *
     * @param entity
     */
    @Override
    public void saveConnection(SshConnectionEntity entity) {
        sshConnectionMapper.insert(sshConnectionConverter.toPO(entity));
    }

    /**
     * 更新SSH连接配置
     *
     * @param entity
     */
    @Override
    public void updateConnection(SshConnectionEntity entity) {
        sshConnectionMapper.updateById(sshConnectionConverter.toPO(entity));
    }

    /**
     * 删除SSH连接配置
     *
     * @param connectionId
     */
    @Override
    public void deleteConnection(String connectionId) {
        sshConnectionMapper.deleteByConnectionId(connectionId);
    }

    /**
     * 根据连接ID查询
     *
     * @param connectionId
     */
    @Override
    public SshConnectionEntity queryConnectionById(String connectionId) {
        return sshConnectionConverter.toDomain(sshConnectionMapper.queryByConnectionId(connectionId));
    }

    /**
     * 查询用户的所有连接
     *
     * @param userId
     */
    @Override
    public List<SshConnectionEntity> queryConnectionListByUserId(String userId) {
        return sshConnectionConverter.toDomainList(sshConnectionMapper.queryListByUserId(userId));
    }

    /**
     * 保存/更新高级配置
     *
     * @param entity
     */
    @Override
    public void saveConnectionConfig(SshConnectionConfigEntity entity) {
        sshConnectionConfigMapper.insertOrUpdate(sshConnectionConverter.toConfigPO(entity));
    }

    /**
     * 根据连接ID查询高级配置
     *
     * @param connectionId
     */
    @Override
    public SshConnectionConfigEntity queryConnectionConfigById(String connectionId) {
        return sshConnectionConverter.toConfigDomain(sshConnectionConfigMapper.queryByConnectionId(connectionId));
    }
}
