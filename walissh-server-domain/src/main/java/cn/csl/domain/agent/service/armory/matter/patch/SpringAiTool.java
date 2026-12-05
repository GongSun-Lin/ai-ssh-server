package cn.csl.domain.agent.service.armory.matter.patch;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.adk.tools.BaseTool;
import com.google.adk.tools.ToolContext;
import com.google.genai.types.FunctionDeclaration;
import com.google.genai.types.Schema;
import com.google.genai.types.Type;
import io.reactivex.rxjava3.core.Single;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 将 Spring AI 的 {@link ToolCallback} 适配为 ADK 的 {@link BaseTool}。
 *
 * <p>ADK 的 {@code LlmAgent.builder().tools(...)} 只接受 {@link BaseTool} 或
 * {@code BaseToolset}，无法直接接收 Spring AI 的 {@link ToolCallback}。本类负责：
 * <ul>
 *     <li>把 Spring AI 的工具定义（name/description/inputSchema）转换成 ADK 的
 *     {@link FunctionDeclaration}，供 ADK 声明工具；</li>
 *     <li>在 ADK 决定执行工具时，把参数序列化为 JSON 后委托给原始
 *     {@link ToolCallback} 执行，使 ADK 的 before/afterToolCallback 等回调真正生效。</li>
 * </ul>
 *
 * @Author 陈世流
 * @Date 2026/11/28 18:40
 */
public class SpringAiTool extends BaseTool {

    private static final Logger log = LoggerFactory.getLogger(SpringAiTool.class);

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    /**
     * 原始 Spring AI 工具回调
     */
    private final ToolCallback toolCallback;

    /**
     * 由原始工具定义转换而来的 ADK 声明
     */
    private final FunctionDeclaration functionDeclaration;

    public SpringAiTool(ToolCallback toolCallback) {
        super(toolCallback.getToolDefinition().name(), toolCallback.getToolDefinition().description());
        this.toolCallback = toolCallback;
        this.functionDeclaration = buildDeclaration(toolCallback.getToolDefinition());
    }

    /**
     * 获取原始 Spring AI 工具回调，便于下游（如自定义 BaseLlm）直接复用其完整 schema。
     *
     * @return 原始 ToolCallback
     */
    public ToolCallback toolCallback() {
        return toolCallback;
    }

    @Override
    public Optional<FunctionDeclaration> declaration() {
        return Optional.of(functionDeclaration);
    }

    /**
     * ADK 执行工具时调用。
     *
     * @param args        工具参数
     * @param toolContext ADK 工具上下文
     * @return 工具执行结果
     */
    @Override
    public Single<Map<String, Object>> runAsync(Map<String, Object> args, ToolContext toolContext) {
        return Single.fromCallable(() -> invoke(args == null ? Map.of() : args));
    }

    private Map<String, Object> invoke(Map<String, Object> args) throws Exception {
        // Spring AI 的工具入参统一是 JSON 字符串
        String input = OBJECT_MAPPER.writeValueAsString(args);
        log.debug("ADK 执行工具 [{}]，入参：{}", name(), input);
        String output = toolCallback.call(input);
        if (StringUtils.isBlank(output)) {
            return new LinkedHashMap<>();
        }
        try {
            // 多数 MCP 工具返回 JSON 对象，直接作为 functionResponse 的 response
            return OBJECT_MAPPER.readValue(output, MAP_TYPE);
        } catch (Exception e) {
            // 非 JSON 的普通文本结果，包装一层，避免丢失内容
            return Map.of("result", output);
        }
    }

    /**
     * 把 Spring AI 工具定义转换为 ADK 的 FunctionDeclaration。
     */
    private static FunctionDeclaration buildDeclaration(ToolDefinition definition) {
        definition.description();
        FunctionDeclaration.Builder builder = FunctionDeclaration.builder()
                .name(definition.name())
                .description(definition.description());

        Schema parameters = parseInputSchema(definition.inputSchema());
        if (parameters != null) {
            builder.parameters(parameters);
        }
        return builder.build();
    }

    /**
     * 解析 Spring AI 的 JSON Schema 入参定义，并转换为 ADK Schema。
     */
    private static Schema parseInputSchema(String inputSchema) {
        if (inputSchema == null || inputSchema.isBlank()) {
            return Schema.builder().type(Type.Known.OBJECT).build();
        }
        try {
            Map<String, Object> json = OBJECT_MAPPER.readValue(inputSchema, MAP_TYPE);
            return toSchema(json);
        } catch (Exception e) {
            // schema 不可解析时退化为空对象，至少保证工具可以被声明
            return Schema.builder().type(Type.Known.OBJECT).build();
        }
    }

    private static Schema toSchema(Map<String, Object> json) {
        Schema.Builder builder = Schema.builder();

        Object type = json.get("type");
        if (type instanceof String typeText) {
            builder.type(typeText);
        } else if (json.containsKey("properties")) {
            builder.type(Type.Known.OBJECT);
        }

        if (json.get("description") instanceof String description) {
            builder.description(description);
        }

        if (json.get("properties") instanceof Map<?, ?> properties) {
            Map<String, Schema> propertySchemas = new LinkedHashMap<>();
            properties.forEach((key, value) -> {
                if (value instanceof Map<?, ?> valueMap) {
                    propertySchemas.put(String.valueOf(key), toSchema(castToMap(valueMap)));
                }
            });
            builder.properties(propertySchemas);
        }

        if (json.get("required") instanceof List<?> required) {
            List<String> requiredNames = new ArrayList<>(required.size());
            for (Object item : required) {
                requiredNames.add(String.valueOf(item));
            }
            builder.required(requiredNames);
        }

        if (json.get("items") instanceof Map<?, ?> items) {
            builder.items(toSchema(castToMap(items)));
        }

        if (json.get("enum") instanceof List<?> enumValues) {
            List<String> values = new ArrayList<>(enumValues.size());
            for (Object item : enumValues) {
                values.add(String.valueOf(item));
            }
            builder.enum_(values);
        }

        if (json.get("format") instanceof String format) {
            builder.format(format);
        }

        return builder.build();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castToMap(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }
}
