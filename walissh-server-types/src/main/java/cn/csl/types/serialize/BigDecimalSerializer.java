package cn.csl.types.serialize;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdSerializer;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * BigDecimal 序列化器
 */
public class BigDecimalSerializer extends StdSerializer<BigDecimal> {

    public static final BigDecimalSerializer instance = new BigDecimalSerializer();

    public BigDecimalSerializer() {
        super(BigDecimal.class);
    }

    @Override
    public void serialize(BigDecimal value, JsonGenerator jsonGenerator, SerializationContext serializationContext) {
        if (value != null) {
            // 保留两位小数，四舍五入
            jsonGenerator.writeString(value.setScale(2, RoundingMode.HALF_UP).toString());
        }
    }
}
