package cn.csl.types.enums.user;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import cn.csl.types.common.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 用户角色枚举
 *
 */
@Getter
@RequiredArgsConstructor
public enum UserRoleEnum implements BaseEnum<Integer> {

    SUPER_ADMIN("超级管理员", 0, "super_admin"),
    ADMIN("管理员", 1, "admin"),
    USER("用户", 2, "user"),
    VIP("会员", 3, "vip");

    private final String name;
    @EnumValue
    private final Integer value;
    @JsonValue // 返回json时使用
    private final String text;

}
