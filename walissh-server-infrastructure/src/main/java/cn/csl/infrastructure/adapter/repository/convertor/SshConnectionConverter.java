package cn.csl.infrastructure.adapter.repository.convertor;

import cn.csl.domain.ssh.model.entity.SshConnectionConfigEntity;
import cn.csl.domain.ssh.model.entity.SshConnectionEntity;
import cn.csl.domain.ssh.model.valobj.enums.YesNoEnum;
import cn.csl.infrastructure.dao.po.SshConnectionConfigPO;
import cn.csl.infrastructure.dao.po.SshConnectionPO;
import cn.csl.types.utils.PasswordEncryptor;
import org.apache.commons.lang3.StringUtils;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;

import java.util.List;

/**
 * SSH 连接对象转换器：PO（持久化对象） ↔ 领域实体。
 * <p>密码 / 私钥在写入 PO 前加密、读出后解密，加解密逻辑通过 default 方法调用工具类完成。</p>
 */
@Mapper(componentModel = "spring")
public interface SshConnectionConverter {

    // ==================== SSH 连接 ====================

    /**
     * 领域对象转数据对象（密码 / 私钥加密）
     */
    @Mapping(target = "password", source = "password", qualifiedByName = "encryptCredential")
    @Mapping(target = "privateKey", source = "privateKey", qualifiedByName = "encryptCredential")
    @Mapping(target = "deleted", ignore = true)
    SshConnectionPO toPO(SshConnectionEntity entity);

    /**
     * 数据对象转领域对象（密码 / 私钥解密）
     */
    @Mapping(target = "password", source = "password", qualifiedByName = "decryptCredential")
    @Mapping(target = "privateKey", source = "privateKey", qualifiedByName = "decryptCredential")
    SshConnectionEntity toDomain(SshConnectionPO po);

    List<SshConnectionPO> toPOList(List<SshConnectionEntity> entityList);

    List<SshConnectionEntity> toDomainList(List<SshConnectionPO> poList);

    // ==================== SSH 高级配置 ====================

    /**
     * 高级配置领域对象转数据对象
     */
    SshConnectionConfigPO toConfigPO(SshConnectionConfigEntity entity);

    /**
     * 高级配置数据对象转领域对象
     */
    SshConnectionConfigEntity toConfigDomain(SshConnectionConfigPO po);

    // ==================== 加解密辅助 ====================

    /**
     * 凭据加密：空值 / 已加密的值原样返回
     */
    @Named("encryptCredential")
    default String encryptCredential(String raw) {
        return PasswordEncryptor.encrypt(raw);
    }

    /**
     * 凭据解密：空值 / 明文原样返回
     */
    @Named("decryptCredential")
    default String decryptCredential(String cipherText) {
        return PasswordEncryptor.decrypt(cipherText);
    }

    /**
     * 写入数据库前标记已加密：存在密码或私钥即视为已加密
     */
    @AfterMapping
    default void markEncrypted(SshConnectionEntity entity, @MappingTarget SshConnectionPO po) {
        if (StringUtils.isNotBlank(po.getPassword()) || StringUtils.isNotBlank(po.getPrivateKey())) {
            po.setEncrypted(YesNoEnum.YES);
        } else if (po.getEncrypted() == null) {
            po.setEncrypted(YesNoEnum.YES);
        }
    }
}
