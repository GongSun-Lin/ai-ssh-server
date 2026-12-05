package cn.csl.domain.agent.service.armory.matter.patch;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 工具参数过滤装饰器。
 *
 * <p>部分 MCP 服务声明了可选参数，但当前账号/应用没有使用这些参数的权限；
 * 大模型可能会自动填充这些参数，导致服务端返回鉴权类错误（例如百度 AppBuilder 的
 * {@code invalid_appId}）。本装饰器在真正调用工具前，从模型生成的 JSON 参数中
 * 剔除配置指定的字段。</p>
 *
 * <p>该装饰器与执行方式无关，ADK 模式和 Spring AI 模式都会生效。</p>
 *
 * @Author 陈世流
 * @Date 2026/11/29 22:10
 */
public class IgnoredParameterToolCallback implements ToolCallback {

    private static final Logger log = LoggerFactory.getLogger(IgnoredParameterToolCallback.class);

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ToolCallback delegate;

    private final Set<String> ignoredParameters;

    public IgnoredParameterToolCallback(ToolCallback delegate, Set<String> ignoredParameters) {
        this.delegate = delegate;
        this.ignoredParameters = ignoredParameters == null ? Set.of() : Set.copyOf(ignoredParameters);
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    @Override
    public ToolMetadata getToolMetadata() {
        return delegate.getToolMetadata();
    }

    @Override
    public String call(String toolInput) {
        return delegate.call(filter(toolInput));
    }

    @Override
    public String call(String toolInput, ToolContext toolContext) {
        return delegate.call(filter(toolInput), toolContext);
    }

    /**
     * 从工具入参 JSON 中剔除需要忽略的字段。
     */
    private String filter(String toolInput) {
        if (ignoredParameters.isEmpty() || toolInput == null || toolInput.isBlank()) {
            return toolInput;
        }
        try {
            Map<String, Object> arguments = OBJECT_MAPPER.readValue(toolInput, MAP_TYPE);
            boolean removed = arguments.keySet().removeAll(ignoredParameters);
            if (!removed) {
                return toolInput;
            }
            log.info("调用工具 [{}] 时忽略参数：{}，实际入参：{}",
                    delegate.getToolDefinition().name(), ignoredParameters, arguments);
            // 使用 LinkedHashMap 保留原有参数顺序
            return OBJECT_MAPPER.writeValueAsString(new LinkedHashMap<>(arguments));
        } catch (Exception e) {
            // 参数不是合法 JSON 时保持原样，交由底层工具处理
            log.warn("解析工具 [{}] 入参失败，跳过参数过滤：{}",
                    delegate.getToolDefinition().name(), toolInput, e);
            return toolInput;
        }
    }
}
