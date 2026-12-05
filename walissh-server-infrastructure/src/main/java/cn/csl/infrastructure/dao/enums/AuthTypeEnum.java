package cn.csl.infrastructure.dao.enums;

import cn.csl.types.common.BaseEnum;
import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 加密类型枚举
 */
@Getter
@RequiredArgsConstructor
public enum AuthTypeEnum implements BaseEnum<Integer> {


    PASSWORD("未加密", 1),
    PRIVATE_KEY("已加密", 2);

    private final String text;
    @JsonValue // 返回json时使用
    @EnumValue
    private final Integer value;
}