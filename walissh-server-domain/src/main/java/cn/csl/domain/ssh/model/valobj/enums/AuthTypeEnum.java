package cn.csl.domain.ssh.model.valobj.enums;

import cn.csl.types.common.BaseEnum;
import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * SSH认证类型枚举
 */
@Getter
@AllArgsConstructor
public enum AuthTypeEnum  implements BaseEnum<Integer> {

    PASSWORD(1, "密码认证"),
    PRIVATE_KEY(2, "私钥认证");

    @EnumValue
    @JsonValue
    private final Integer value;
    private final String desc;

    public static AuthTypeEnum fromCode(int code) {
        for (AuthTypeEnum value : values()) {
            if (value.value == code) {
                return value;
            }
        }
        return PASSWORD;
    }

}
