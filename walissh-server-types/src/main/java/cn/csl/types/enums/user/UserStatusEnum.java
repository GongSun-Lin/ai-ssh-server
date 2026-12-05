package cn.csl.types.enums.user;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import cn.csl.types.common.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 用户状态枚举（与角色解耦）
 */
@Getter
@RequiredArgsConstructor
public enum UserStatusEnum implements BaseEnum<Integer> {

    NORMAL("正常", 0, "normal"),
    BANNED("已封禁", 1, "banned");

    private final String name;
    @JsonValue // 返回json时使用
    @EnumValue
    private final Integer value;
    private final String text;

}
