package cn.csl.types.utils;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.ThrowUtils;
import lombok.experimental.UtilityClass;
import org.apache.commons.lang3.StringUtils;

import java.lang.reflect.Type;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * json 序列化工具
 */
@UtilityClass // lombok注解 标记当前类为工具类，防止实例化，所有方法都是静态方法
public class GsonUtils {



    /**
     * 通过TypeToken解决泛型擦除问题，支持复杂对象图转换
     * 简单易用支持复杂类型 hutool 不支持复杂类型转换
     * String tags = question.getTags();  json 格式字符串 "【\"a\",\"b\"]"
     * questionVO.setTags(gson.fromJson(tags, new TypeToken<List<String>>() {
     * }.getType())); 把 tags 转换为 List<String> 类型
     */
    public static final Gson GSON = new GsonBuilder()
            // 长日期格式，避免 Date 被转成数字时间戳
            .setDateFormat("yyyy-MM-dd HH:mm:ss")
            // 可选 设置 Long 类型序列化为 String
//            .setLongSerializationPolicy(LongSerializationPolicy.STRING)
            // null 值也参与序列化（默认 Gson 会忽略 null）
            .serializeNulls()
            // 禁掉 HTML 转义（默认会把 < > 转成 unicode）
            .disableHtmlEscaping()
            // JDK 9+ 开始模块强封装：禁止 Gson 反射读写 java.* 内部字段，否则抛 InaccessibleObjectException
            .addReflectionAccessFilter(ReflectionAccessFilter.BLOCK_INACCESSIBLE_JAVA)
            // java.time 没有内置适配器，必须显式注册，否则会走反射读 Duration.seconds 而报错
            .registerTypeAdapter(Duration.class, new DurationAdapter())
            .registerTypeAdapter(Instant.class, new InstantAdapter())
            .registerTypeAdapter(LocalDate.class, new LocalDateAdapter())
            .registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter())
            .create();

    /**
     * 复杂类型请自行 new TypeToken 实例
     * List<Map<String, Object>> list =  GSON.fromJson(json, new TypeToken<List<Map<String, Object>>>() {}.getType());
     * List<Map<String, List<User>>> list =  GSON.fromJson(json, new TypeToken<List<Map<String, List<User>>>>() {}.getType());
     * Map<String, Map<String,List<User>>> list =  GSON.fromJson(json, new TypeToken<Map<String, Map<String,List<User>>>()() {}.getType());
     */

    // 最常用的快捷方法（日常够用）
    /**
     * JSON → 简单类型对象（非泛型）
     * <pre>
     * User user = fromJson(json, User.class);
     * </pre>
     */
    public static <T> T fromJson(String json, Class<T> clazz) {
        ThrowUtils.throwIf(StringUtils.isBlank(json), ResponseCode.PARAMS_ERROR, "json 不能为空");
        ThrowUtils.throwIf(clazz == null, ResponseCode.PARAMS_ERROR, "转换类型不能为空");
        return GSON.fromJson(json, clazz);
    }

    /**
     * JSON → List&lt;T&gt;（最常用，和 Hutool 的 toList 一样简洁）
     * <pre>
     * List&lt;String&gt; list = toList(json, String.class);
     * List&lt;User&gt;   list = toList(json, User.class);
     * </pre>
     */
    public static <T> List<T> toList(String json, Class<T> elementType) {
        ThrowUtils.throwIf(StringUtils.isBlank(json), ResponseCode.PARAMS_ERROR, "json 不能为空");
        ThrowUtils.throwIf(elementType == null, ResponseCode.PARAMS_ERROR, "转换类型不能为空");
        return GSON.fromJson(json, TypeToken.getParameterized(List.class, elementType).getType());
    }

    /**
     * JSON → List&lt;Map&lt;K, V&gt;&gt;
     * <pre>
     * // 表格数据：每行是一个 Map
     * List&lt;Map&lt;String, Object&gt;&gt; list = toListMap(json, String.class, Object.class);
     * // 键值对列表
     * List&lt;Map&lt;String, String&gt;&gt; list = toListMap(json, String.class, String.class);
     * </pre>
     * 和上面的相比这个可以指定 Map 的泛型
     *
     * @param <K>       内层 Map 的键类型
     * @param <V>       内层 Map 的值类型
     * @param json      JSON 字符串（数组格式）
     * @param keyType   内层 Map 的键类型 Class
     * @param valueType 内层 Map 的值类型 Class
     * @return List&lt;Map&lt;K, V&gt;&gt; 反序列化后的 Map 列表
     */
    public static <K, V> List<Map<K, V>> toListMap(String json, Class<K> keyType, Class<V> valueType) {
        ThrowUtils.throwIf(StringUtils.isBlank(json), ResponseCode.PARAMS_ERROR, "json 不能为空");
        ThrowUtils.throwIf(keyType == null, ResponseCode.PARAMS_ERROR, "转换类型不能为空");
        ThrowUtils.throwIf(valueType == null, ResponseCode.PARAMS_ERROR, "转换类型不能为空");
        return GSON.fromJson(json, TypeToken.getParameterized(List.class, Map.class, keyType, valueType).getType());
    }

    /**
     * JSON → Map&lt;K, V&gt;
     * <pre>
     * Map&lt;String, Object&gt; map = toMap(json, String.class, Object.class);
     * </pre>
     */
    public static <K, V> Map<K, V> toMap(String json, Class<K> keyType, Class<V> valueType) {
        ThrowUtils.throwIf(StringUtils.isBlank(json), ResponseCode.PARAMS_ERROR, "json 不能为空");
        ThrowUtils.throwIf(keyType == null, ResponseCode.PARAMS_ERROR, "转换类型不能为空");
        ThrowUtils.throwIf(valueType == null, ResponseCode.PARAMS_ERROR, "转换类型不能为空");
        return GSON.fromJson(json, TypeToken.getParameterized(Map.class, keyType, valueType).getType());
    }

    // 常见嵌套结构（省去 TypeToken 匿名类）

    /**
     * JSON → Map&lt;K, List&lt;V&gt;&gt;
     * <pre>
     * Map&lt;String, List&lt;User&gt;&gt; map = toMapList(json, String.class, User.class);
     * </pre>
     */
    public static <K, V> Map<K, List<V>> toMapList(String json, Class<K> keyType, Class<V> valueType) {
        ThrowUtils.throwIf(StringUtils.isBlank(json), ResponseCode.PARAMS_ERROR, "json 不能为空");
        ThrowUtils.throwIf(keyType == null, ResponseCode.PARAMS_ERROR, "转换类型不能为空");
        ThrowUtils.throwIf(valueType == null, ResponseCode.PARAMS_ERROR, "转换类型不能为空");
        Type listType = TypeToken.getParameterized(List.class, valueType).getType();
        return GSON.fromJson(json, TypeToken.getParameterized(Map.class, keyType, listType).getType());
    }

    /**
     * JSON → List&lt;List&lt;T&gt;&gt;
     * <pre>
     * List&lt;List&lt;String&gt;&gt; nested = toListOfList(json, String.class);
     * </pre>
     */
    public static <T> List<List<T>> toListOfList(String json, Class<T> elementType) {
        ThrowUtils.throwIf(StringUtils.isBlank(json), ResponseCode.PARAMS_ERROR, "json 不能为空");
        ThrowUtils.throwIf(elementType == null, ResponseCode.PARAMS_ERROR, "转换类型不能为空");
        Type innerListType = TypeToken.getParameterized(List.class, elementType).getType();
        return GSON.fromJson(json, TypeToken.getParameterized(List.class, innerListType).getType());
    }

    /**
     * 对象 → JSON 字符串
     */
    public static String toJson(Object obj) {
        return GSON.toJson(obj);
    }

    /** Duration 适配器：序列化为 ISO-8601 字符串，兼容数字毫秒反序列化 */
    static final class DurationAdapter implements JsonSerializer<Duration>, JsonDeserializer<Duration> {
        @Override
        public JsonElement serialize(Duration src, Type type, JsonSerializationContext ctx) {
            return new JsonPrimitive(src.toString());
        }

        @Override
        public Duration deserialize(JsonElement json, Type type, JsonDeserializationContext ctx) {
            JsonPrimitive primitive = json.getAsJsonPrimitive();
            return primitive.isNumber() ? Duration.ofMillis(primitive.getAsLong()) : Duration.parse(primitive.getAsString());
        }
    }

    /** Instant 适配器 */
    static final class InstantAdapter implements JsonSerializer<Instant>, JsonDeserializer<Instant> {
        @Override
        public JsonElement serialize(Instant src, Type type, JsonSerializationContext ctx) {
            return new JsonPrimitive(src.toString());
        }

        @Override
        public Instant deserialize(JsonElement json, Type type, JsonDeserializationContext ctx) {
            return Instant.parse(json.getAsString());
        }
    }

    /** LocalDate 适配器 */
    static final class LocalDateAdapter implements JsonSerializer<LocalDate>, JsonDeserializer<LocalDate> {
        private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

        @Override
        public JsonElement serialize(LocalDate src, Type type, JsonSerializationContext ctx) {
            return new JsonPrimitive(src.format(FORMATTER));
        }

        @Override
        public LocalDate deserialize(JsonElement json, Type type, JsonDeserializationContext ctx) {
            return LocalDate.parse(json.getAsString(), FORMATTER);
        }
    }

    /** LocalDateTime 适配器 */
    static final class LocalDateTimeAdapter implements JsonSerializer<LocalDateTime>, JsonDeserializer<LocalDateTime> {
        private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        @Override
        public JsonElement serialize(LocalDateTime src, Type type, JsonSerializationContext ctx) {
            return new JsonPrimitive(src.format(FORMATTER));
        }

        @Override
        public LocalDateTime deserialize(JsonElement json, Type type, JsonDeserializationContext ctx) {
            return LocalDateTime.parse(json.getAsString(), FORMATTER);
        }
    }
}