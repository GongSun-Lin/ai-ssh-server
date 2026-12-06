package cn.csl.trigger.http.converter;

import cn.csl.api.dto.request.ssh.SshConnectionRequestDTO;
import cn.csl.api.dto.response.ssh.SshConnectionResponseDTO;
import cn.csl.domain.ssh.model.entity.SshConnectionConfigEntity;
import cn.csl.domain.ssh.model.entity.SshConnectionEntity;
import cn.csl.domain.ssh.model.valobj.enums.AuthTypeEnum;
import cn.csl.domain.ssh.model.valobj.enums.SshConnectionStatusEnum;
import cn.csl.domain.ssh.model.valobj.enums.YesNoEnum;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * SSH 连接 API 对象 ↔ 领域对象转换器。
 * <p>只存在于 trigger 层：入参 DTO → 领域实体，领域实体 → 出参 DTO。</p>
 */
@Mapper(componentModel = "spring")
public interface SshConnectionApiConverter {

    // ==================== Request DTO → 领域实体 ====================

    /**
     * 请求 DTO → SSH 连接实体
     * <p>authType 为 Integer，按 code 转枚举，为空时默认密码认证。</p>
     */
    @Mapping(target = "authType", source = "authType", qualifiedByName = "intToAuthType")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "encrypted", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    SshConnectionEntity toEntity(SshConnectionRequestDTO dto);

    /**
     * 请求 DTO → SSH 高级配置实体
     * <p>compression / strictHostKeyCheck 为 Boolean，转 YesNoEnum；为空时保留 null 交由领域层设默认值。</p>
     */
    @Mapping(target = "compression", source = "compression", qualifiedByName = "booleanToYesNo")
    @Mapping(target = "strictHostKeyCheck", source = "strictHostKeyCheck", qualifiedByName = "booleanToYesNo")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "connectionId", ignore = true)
    @Mapping(target = "knownHosts", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    SshConnectionConfigEntity toConfigEntity(SshConnectionRequestDTO dto);

    // ==================== 领域实体 → Response DTO ====================

    /**
     * SSH 连接实体 → 响应 DTO
     */
    @Mapping(target = "authType", source = "authType", qualifiedByName = "authTypeToInt")
    @Mapping(target = "status", source = "status", qualifiedByName = "statusToInt")
    @Mapping(target = "encrypted", source = "encrypted", qualifiedByName = "yesNoToInt")
    SshConnectionResponseDTO toResponseDTO(SshConnectionEntity entity);

    /**
     * SSH 连接实体列表 → 响应 DTO 列表
     */
    List<SshConnectionResponseDTO> toResponseDTOList(List<SshConnectionEntity> entityList);

    // ==================== 类型转换辅助 ====================

    /**
     * 认证类型 code → 枚举，为空默认密码认证
     */
    @Named("intToAuthType")
    default AuthTypeEnum intToAuthType(Integer authType) {
        return authType == null ? AuthTypeEnum.PASSWORD : AuthTypeEnum.fromCode(authType);
    }

    /**
     * 认证类型枚举 → code
     */
    @Named("authTypeToInt")
    default Integer authTypeToInt(AuthTypeEnum authType) {
        return authType == null ? null : authType.getValue();
    }

    /**
     * 连接状态枚举 → code
     */
    @Named("statusToInt")
    default Integer statusToInt(SshConnectionStatusEnum status) {
        return status == null ? null : status.getValue();
    }

    /**
     * 是否枚举 → code
     */
    @Named("yesNoToInt")
    default Integer yesNoToInt(YesNoEnum value) {
        return value == null ? null : value.getValue();
    }

    /**
     * Boolean → 是否枚举，为空保留 null 交由领域层设默认值
     */
    @Named("booleanToYesNo")
    default YesNoEnum booleanToYesNo(Boolean value) {
        return value == null ? null : (value ? YesNoEnum.YES : YesNoEnum.NO);
    }
}
