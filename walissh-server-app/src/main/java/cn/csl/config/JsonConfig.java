package cn.csl.config;

import cn.hutool.core.date.DatePattern;
import cn.csl.types.serialize.BigDecimalSerializer;
import cn.csl.types.serialize.TrimStringDeserializer;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.ext.javatime.deser.LocalDateDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalTimeDeserializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateSerializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.ext.javatime.ser.LocalTimeSerializer;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Spring MVC Json 配置
 *
 */
@Configuration
public class JsonConfig {

    /**
     * 添加 Long 转 json 精度丢失的配置
     * 添加 LocalDateTime 格式化配置
     * 添加 BigDecimal 保留两位小数的配置
     */
    @Bean
    public JsonMapperBuilderCustomizer jsonMapperBuilderCustomizer() {
        return builder -> {
            // 日期格式化
            DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern(DatePattern.NORM_DATETIME_PATTERN);
            DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern(DatePattern.NORM_TIME_PATTERN);
            DateTimeFormatter DateFormatter = DateTimeFormatter.ofPattern(DatePattern.NORM_DATE_PATTERN);

            // Jackson 3 中该特性由 DeserializationFeature 迁移到 DateTimeFeature
            builder.disable(DateTimeFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE);

            SimpleModule module = new SimpleModule("globalJsonModule");
            // 添加 Long 转 json 字符串的配置
            module.addSerializer(Long.class, ToStringSerializer.instance);
            module.addSerializer(Long.TYPE, ToStringSerializer.instance);
            // 添加 BigInteger 转 json 字符串的配置
            module.addSerializer(BigInteger.class, ToStringSerializer.instance);
            // 添加 BigDecimal 转 json 字符串的配置
            module.addSerializer(BigDecimal.class, BigDecimalSerializer.instance);
            module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(dateTimeFormatter));
            // 添加 LocalDateTime 反序列化配置
            module.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(dateTimeFormatter));
            // 添加 LocalDate 格式化配置
            module.addSerializer(LocalDate.class, new LocalDateSerializer(DateFormatter));
            // 添加 LocalDate 反序列化配置
            module.addDeserializer(LocalDate.class, new LocalDateDeserializer(DateFormatter));
            // 添加 LocalTime 格式化配置
            module.addSerializer(LocalTime.class, new LocalTimeSerializer(timeFormatter));
            // 添加 LocalTime 反序列化配置
            module.addDeserializer(LocalTime.class, new LocalTimeDeserializer(timeFormatter));
            // 添加 String 去除首尾空格的配置
            module.addDeserializer(String.class, new TrimStringDeserializer());

            // 添加模块
            builder.addModule(module);
        };
    }
}