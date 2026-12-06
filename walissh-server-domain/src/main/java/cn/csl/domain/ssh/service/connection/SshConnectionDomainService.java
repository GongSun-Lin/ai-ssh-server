package cn.csl.domain.ssh.service.connection;

import cn.csl.domain.ssh.adapter.port.ISshSessionPort;
import cn.csl.domain.ssh.adapter.repository.ISshConnectionRepository;
import cn.csl.domain.ssh.model.entity.SshConnectionConfigEntity;
import cn.csl.domain.ssh.model.entity.SshConnectionEntity;
import cn.csl.domain.ssh.model.valobj.enums.AuthTypeEnum;
import cn.csl.domain.ssh.model.valobj.enums.SshConnectionStatusEnum;
import cn.csl.domain.ssh.model.valobj.enums.YesNoEnum;
import cn.csl.domain.ssh.service.ISshConnectionDomainService;
import cn.csl.types.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SshConnectionDomainService implements ISshConnectionDomainService {
    private final ISshConnectionRepository sshConnectionRepository;
    private final ISshSessionPort sshSessionPort;

    /**
     * 创建SSH连接
     *
     * @param entity
     * @param configEntity
     */
    @Override
    public void createConnection(SshConnectionEntity entity, SshConnectionConfigEntity configEntity) {
        // 1.校验必填字段
        entity.validate();

        // 2.生成连接ID
        if (StringUtils.isBlank(entity.getConnectionId())) {
            entity.setConnectionId(UUID.randomUUID().toString().replace("-", ""));
        }

        // 3.设置默认值
        entity.setStatus(SshConnectionStatusEnum.DISCONNECTED);
        if (entity.getPort() == null) {
            entity.setPort(22);
        }
        if (entity.getEncrypted() == null) {
            entity.setEncrypted(YesNoEnum.YES);
        }
        if (StringUtils.isBlank(entity.getUserId())) {
            entity.setUserId("default");
        }
        clearUnusedCredential(entity);

        // 4.保存连接
        sshConnectionRepository.saveConnection(entity);

        // 5.保存高级配置
        if (configEntity != null) {
            configEntity.setConnectionId(entity.getConnectionId());
            configEntity.withDefaults();
            sshConnectionRepository.saveConnectionConfig(configEntity);
        }

        log.info("SSH连接创建成功 connectionId={}", entity.getConnectionId());
    }

    /**
     * 更新SSH连接
     *
     * @param entity
     * @param configEntity
     */
    @Override
    public void updateConnection(SshConnectionEntity entity, SshConnectionConfigEntity configEntity) {
        // 1. 校验必填字段
        entity.validate();

        // 2. 检查连接是否存在，并获取原有数据
        SshConnectionEntity existing = sshConnectionRepository.queryConnectionById(entity.getConnectionId());
        if (existing == null) {
            throw new IllegalArgumentException("连接不存在");
        }

        // 3. 沿用主键，并让密码/私钥留空时保留原值
        entity.setId(existing.getId());
        if (entity.getAuthType() == AuthTypeEnum.PRIVATE_KEY) {
            if (StringUtils.isBlank(entity.getPrivateKey())) {
                entity.setPrivateKey(existing.getPrivateKey());
            }
            entity.setPassword("");
        } else {
            if (StringUtils.isBlank(entity.getPassword())) {
                entity.setPassword(existing.getPassword());
            }
            entity.setPrivateKey("");
        }
        // encrypted 保留原值
        if (entity.getEncrypted() == null) {
            entity.setEncrypted(existing.getEncrypted());
        }

        // 4. 更新连接
        sshConnectionRepository.updateConnection(entity);

        // 5. 更新高级配置
        if (configEntity != null) {
            configEntity.setConnectionId(entity.getConnectionId());
            sshConnectionRepository.saveConnectionConfig(configEntity);
        }

        log.info("SSH连接更新成功 connectionId={}", entity.getConnectionId());
    }

    /**
     * 删除SSH连接
     *
     * @param connectionId
     */
    @Override
    public void deleteConnection(String connectionId) {
        if (StringUtils.isBlank(connectionId)) {
            throw new IllegalArgumentException("连接ID不能为空");
        }
        sshConnectionRepository.deleteConnection(connectionId);
        log.info("SSH连接删除成功 connectionId={}", connectionId);
    }

    /**
     * 查询单个连接
     *
     * @param connectionId
     */
    @Override
    public SshConnectionEntity getConnection(String connectionId) {
        return sshConnectionRepository.queryConnectionById(connectionId);
    }

    /**
     * 查询用户的所有连接
     *
     * @param userId
     */
    @Override
    public List<SshConnectionEntity> getConnectionList(String userId) {
        if (StringUtils.isBlank(userId)) {
            userId = "default";
        }
        return sshConnectionRepository.queryConnectionListByUserId(userId);
    }

    /**
     * 获取连接的高级配置
     *
     * @param connectionId
     */
    @Override
    public SshConnectionConfigEntity getConnectionConfig(String connectionId) {
        return sshConnectionRepository.queryConnectionConfigById(connectionId);
    }

    /**
     * 建立SSH连接
     *
     * @param connectionId 连接ID
     * @return 是否连接成功
     */
    @Override
    public boolean connect(String connectionId) {
        // 1.查询连接信息
        SshConnectionEntity entity = sshConnectionRepository.queryConnectionById(connectionId);
        if (entity == null) {
            throw new BusinessException("连接不存在！");
        }

        // 2.建立 SSH 连接
        boolean success = sshSessionPort.connect(
                connectionId,
                entity.getHost(),
                entity.getPort(),
                entity.getUsername(),
                entity.getPassword(),
                entity.getPrivateKey()
        );

        // 3.更新连接状态
        entity.setStatus(success ? SshConnectionStatusEnum.CONNECTED : SshConnectionStatusEnum.FAILED);
        sshConnectionRepository.updateConnection(entity);

        return success;
    }

    /**
     * 断开SSH连接
     *
     * @param connectionId 连接ID
     */
    @Override
    public void disconnect(String connectionId) {
        // 1. 断开 SSH 连接
        sshSessionPort.disconnect(connectionId);

        // 2. 更新连接状态
        SshConnectionEntity entity = sshConnectionRepository.queryConnectionById(connectionId);
        if (entity != null) {
            entity.setStatus(SshConnectionStatusEnum.DISCONNECTED);
            sshConnectionRepository.updateConnection(entity);
        }
    }

    /**
     * 检查连接是否活跃
     *
     * @param connectionId 连接ID
     * @return 是否已连接
     */
    @Override
    public boolean isConnected(String connectionId) {
        return sshSessionPort.isConnected(connectionId);
    }

    /**
     * 按认证方式清空另一种无关凭据，避免切换认证方式后仍使用旧凭据。
     */
    private void clearUnusedCredential(SshConnectionEntity entity) {
        if (entity.getAuthType() == AuthTypeEnum.PRIVATE_KEY) {
            entity.setPassword("");
        } else {
            entity.setPrivateKey("");
        }
    }
}