package cn.csl.types.enums.common;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import cn.csl.types.common.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 删除状态枚举
 */
@Getter
@RequiredArgsConstructor
public enum DeleteStatusEnum implements BaseEnum<Integer> {

    NOT_DELETE("未删除", 0),
    DELETE("删除", 1);

    private final String text;
    @JsonValue // 返回json时使用
    @EnumValue
    private final Integer value;
}
