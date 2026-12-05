package cn.csl.types.common;

import org.apache.commons.lang3.StringUtils;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.converter.ConverterFactory;

/**
 * 通用枚举参数转换器工厂（表单 / query 参数场景）
 * <p>
 * 非 @RequestBody 的参数绑定走 Spring MVC 的 ConversionService 而非 Jackson，
 * {@link cn.csl.types.common.BaseEnumDeserializer} 不会生效，默认仅支持按 name() 匹配。
 * 注册本工厂后，任意 {@link BaseEnum} 子枚举均可按 value / text / name() 三种形式转换，
 * 与 JSON 入参行为保持一致。
 */
public class StringToBaseEnumConverterFactory implements ConverterFactory<String, BaseEnum> {

    @Override
    public <T extends BaseEnum> Converter<String, T> getConverter(Class<T> targetType) {
        return new StringToBaseEnumConverter<>(targetType);
    }

    private static class StringToBaseEnumConverter<T extends BaseEnum> implements Converter<String, T> {

        private final Class<T> enumClass;

        StringToBaseEnumConverter(Class<T> enumClass) {
            this.enumClass = enumClass;
        }

        @Override
        public T convert(String source) {
            if (StringUtils.isBlank(source)) {
                return null;
            }
            for (T e : enumClass.getEnumConstants()) {
                Object value = e.getValue();
                String valueStr = value == null ? null : String.valueOf(value);
                String text = e.getText();
                String name = ((Enum<?>) e).name();
                if (source.equals(valueStr) || source.equals(text) || source.equals(name)) {
                    return e;
                }
            }
            // 未匹配返回 null（与 BaseEnumDeserializer 保持一致），由业务层参数校验兜底
            return null;
        }
    }
}