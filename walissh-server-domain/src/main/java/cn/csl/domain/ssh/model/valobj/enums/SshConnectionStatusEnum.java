package cn.csl.domain.ssh.model.valobj.enums;

import cn.csl.types.common.BaseEnum;
import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * SSH连接状态枚举
 */
@Getter
@AllArgsConstructor
public enum SshConnectionStatusEnum implements BaseEnum<Integer> {

    DISCONNECTED(0, "未连接"),
    CONNECTED(1, "已连接"),
    CONNECTING(2, "连接中"),
    FAILED(3, "连接失败");

    @EnumValue
    @JsonValue
    private final Integer value;
    private final String desc;

    public static SshConnectionStatusEnum fromCode(int code) {
        for (SshConnectionStatusEnum connectionStatusEnum : values()) {
            if (connectionStatusEnum.value == code) {
                return connectionStatusEnum;
            }
        }
        return DISCONNECTED;
    }
}
