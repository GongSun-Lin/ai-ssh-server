package cn.csl.types.common;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 基本枚举接口
 * <p>
 * 所有枚举实现此接口后，可直接通过 {@code BaseEnum.getXxx(EnumClass.class, ...)} 调用通用方法，
 * 无需在每个枚举中重复编写 getValues / getEnumByValue / getEnumByText。
 * <p>
 * 通过 {@link JsonDeserialize} 绑定 {@link cn.csl.types.common.BaseEnumDeserializer}，所有实现此接口的枚举在
 * JSON 反序列化（入参）时会自动支持按 value / text / name() 三种形式还原，
 *
 * @param <T> value 的类型（如 String、Integer）
 */
@JsonDeserialize(using = cn.csl.types.common.BaseEnumDeserializer.class)
public interface BaseEnum<T> {

    String getText();

    T getValue();

    // 静态工具方法

    /**
     * 获取枚举的所有 value 列表
     *
     * @param enumClass 枚举类
     * @param <E>       枚举类型
     * @param <T>       value 类型
     * @return value 列表
     */
    static <E extends Enum<E> & BaseEnum<T>, T> List<T> getValues(Class<E> enumClass) {
        return Arrays.stream(enumClass.getEnumConstants())
                .map(BaseEnum::getValue)
                .collect(Collectors.toList());
    }

    /**
     * 获取枚举的所有 value 列表
     *
     * @param enumClass 枚举类
     * @param <E>       枚举类型
     * @param <T>       value 类型
     * @return value 列表
     */
    static <E extends Enum<E> & BaseEnum<T>, T> List<String> getTexts(Class<E> enumClass) {
        return Arrays.stream(enumClass.getEnumConstants())
                .map(BaseEnum::getText)
                .collect(Collectors.toList());
    }

    /**
     * 根据 value 获取枚举
     *
     * @param enumClass 枚举类
     * @param value     值
     * @param <E>       枚举类型
     * @param <T>       value 类型
     * @return 枚举实例，未找到返回 null
     */
    static <E extends Enum<E> & BaseEnum<T>, T> E getEnumByValue(Class<E> enumClass, T value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        for (E e : enumClass.getEnumConstants()) {
            if (e.getValue().equals(value)) {
                return e;
            }
        }
        return null;
    }

    /**
     * 根据 text 获取枚举
     *
     * @param enumClass 枚举类
     * @param text      文本
     * @param <E>       枚举类型
     * @return 枚举实例，未找到返回 null
     */
    static <E extends Enum<E> & BaseEnum<?>> E getEnumByText(Class<E> enumClass, String text) {
        if (ObjectUtils.isEmpty(text)) {
            return null;
        }
        for (E e : enumClass.getEnumConstants()) {
            if (e.getText().equals(text)) {
                return e;
            }
        }
        return null;
    }
}
