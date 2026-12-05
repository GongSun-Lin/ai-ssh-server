package cn.csl.infrastructure.dao.enums;

import cn.csl.types.common.BaseEnum;
import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * SSH 连接状态枚举
 */
@Getter
@RequiredArgsConstructor
public enum SshConnectionStatusEnum implements BaseEnum<Integer> {

    DISCONNECTED("未连接", 0),
    CONNECTED("已连接", 1),
    CONNECTING("连接中", 2),
    CONNECT_FAILED("连接失败", 3);

    private final String text;
    @JsonValue // 返回json时使用
    @EnumValue
    private final Integer value;
}