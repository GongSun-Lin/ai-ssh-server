package cn.csl.types.common;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.deser.ContextualDeserializer;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;

/**
 * 通用枚举反序列化器
 * <p>
 * 配合 {@link BaseEnum} 接口上的 {@code @JsonDeserialize(using = BaseEnumDeserializer.class)} 使用，
 * 可让任意 {@link BaseEnum} 子枚举在接收 JSON 入参时，同时支持按 value / text / name() 三种形式还原。
 * <p>
 * 匹配优先级：value（转字符串比较） > text > 枚举名 name()。
 * 未匹配时返回 null（与原 {@code @JsonCreator} 行为保持一致），可在 {@link #deserialize} 中改为抛异常以严格校验。
 *
 * @param <T> value 的类型（如 String、Integer）
 */
@Slf4j
@NoArgsConstructor
@AllArgsConstructor
public class BaseEnumDeserializer<T> extends JsonDeserializer<BaseEnum<T>> implements ContextualDeserializer {

    /**
     * 当前字段对应的具体枚举类（由 {@link #createContextual} 注入）
     */
    private Class<?> enumClass;


    @Override
    public BaseEnum<T> deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        // 缺少具体枚举类型信息，无法匹配，直接返回 null
        if (enumClass == null || !enumClass.isEnum()) {
            return null;
        }
        JsonToken token = p.currentToken();
        if (token == JsonToken.VALUE_NULL) {
            return null;
        }
        // 统一把入参转成字符串再比较，兼容 Integer / String 两种 value 类型
        String input;
        if (token == JsonToken.VALUE_NUMBER_INT) {
            input = String.valueOf(p.getIntValue());
        } else {
            input = p.getValueAsString();
        }
        if (StringUtils.isBlank(input)) {
            return null;
        }
        Object[] constants = enumClass.getEnumConstants();
        if (constants == null) {
            return null;
        }
        for (Object constant : constants) {
            if (!(constant instanceof BaseEnum<?> e)) {
                continue;
            }
            Object value = e.getValue();
            String text = e.getText();
            String name = ((Enum<?>) e).name();
            value = value == null ? null : String.valueOf(value);
            if (input.equals(value) || input.equals(text) || input.equals(name)) {
                @SuppressWarnings("unchecked")
                BaseEnum<T> matchedEnum = (BaseEnum<T>) e;
                return matchedEnum;
            }
        }
        log.debug("BaseEnum 反序列化未匹配: enumClass={}, input={}", enumClass.getName(), input);
        return null;
    }

    /**
     * Jackson 在解析每个枚举类型字段时会回调此方法，把具体类型注入到新的反序列化器实例中。
     */
    @Override
    public JsonDeserializer<?> createContextual(DeserializationContext ctxt, BeanProperty property) {
        JavaType type = ctxt.getContextualType();
        if (type == null && property != null) {
            type = property.getType();
        }
        Class<?> raw = type != null ? type.getRawClass() : null;
        return new BaseEnumDeserializer<>(raw);
    }
}