package cn.csl.domain.ssh.model.valobj.enums;

import cn.csl.types.common.BaseEnum;
import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 是否枚举
 */
@Getter
@RequiredArgsConstructor
public enum YesNoEnum implements BaseEnum<Integer> {

    NO("否", 0),
    YES("是", 1);

    private final String text;
    @JsonValue // 返回json时使用
    @EnumValue
    private final Integer value;
}