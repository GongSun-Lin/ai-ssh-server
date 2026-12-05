package cn.csl.domain.agent.service.armory.matter.mcp.client.impl;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.enums.McpApiKeyLocation;
import cn.csl.domain.agent.service.armory.matter.mcp.client.IToolMcpCreateService;
import cn.csl.types.exception.AgentException;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

import java.net.URL;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * @Author 陈世流
 * @Date 2026/11/28 16:53
 * @Description: SSE MCP服务构建实现类
 */
@Service
@Slf4j
public class SSEIToolMcpCreateServiceImpl implements IToolMcpCreateService {
    private static final String DEFAULT_ENDPOINT = "/mcp";
    private static final String DEFAULT_AUTHORIZATION_HEADER = "Authorization";
    private static final String DEFAULT_API_KEY_QUERY_PARAM = "api_key";
    private static final String DEFAULT_API_KEY_PREFIX = "Bearer ";

    /**
     * 构建工具回调
     *
     * @param toolMcp
     * @return
     * @throws Exception
     */
    @Override
    public ToolCallback[] buildToolCallback(AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp) throws Exception {
        AiAgentConfigTableVO.Module.ChatModel.ToolMcp.SSEServerParameters sseConfig = toolMcp.getSse();

        // 示例地址
        // https://appbuilder.baidu.com/v2/ai_search/mcp
        // 基础地址：https://appbuilder.baidu.com
        // 端点：/v2/ai_search/mcp
        // 密钥鉴权位置：header（默认，Authorization: Bearer xxx）或 query（api-key-query-param 指定参数名）

        // 原始地址
        String originalBaseUri = sseConfig.getBaseUri();
        // 基础地址 默认使用原始地址
        String baseUri = originalBaseUri;
        // SSE 端点
        String sseEndpoint = sseConfig.getSseEndpoint();
        // 请求超时时间
        Integer requestTimeout = sseConfig.getRequestTimeout();

        // 说明没有配置sseEndpoint，可能把完整的地址写到基础地址中，需要进行截取
        if (StringUtils.isBlank(sseEndpoint)) {
            URL url = new URL(originalBaseUri);

            // 请求协议 http 或 https
            String protocol = url.getProtocol();
            // 主机名
            String host = url.getHost();
            // 端口号
            int port = url.getPort();

            // 拼接基础地址
            baseUri = port == -1 ? protocol + "://" + host : protocol + "://" + host + ":" + port;

            // 截取 SSE 端点
            int index = originalBaseUri.indexOf(baseUri);
            if (index != -1) {
                sseEndpoint = originalBaseUri.substring(index + baseUri.length());
            }
        }


        // 如果上面截取后仍为空 sseEndpoint 为空，默认使用 /mcp 路径
        sseEndpoint = StringUtils.isBlank(sseEndpoint) ? DEFAULT_ENDPOINT : sseEndpoint;

        // 构建 MCP 请求传输层
        HttpClientStreamableHttpTransport sseClientTransport = buildStreamableHttpTransport(sseConfig, baseUri, sseEndpoint);

        // 创建 MCP 客户端
        McpSyncClient mcpSyncClient = McpClient
                .sync(sseClientTransport)
                .requestTimeout(Duration.ofMillis(requestTimeout.longValue()))
                .initializationTimeout(Duration.ofSeconds(60))
                .build();
        // 初始化 MCP 客户端
        try {
            McpSchema.InitializeResult initialize = mcpSyncClient.initialize();
            log.info("工具 MCP SSE 初始化 [{}] {}", sseConfig.getName(), initialize);
        } catch (Exception e) {
            log.error("工具 MCP SSE 初始化失败 [{}]，基础地址：{}，端点：{}，鉴权位置：{}",
                    sseConfig.getName(), baseUri, sseEndpoint, sseConfig.getApiKeyLocation(), e);
            throw new AgentException(String.format("工具 MCP [%s] 初始化失败：%s", sseConfig.getName(), rootCauseMessage(e)), e);
        }

        // 构建 SSE MCP 客户端
        return SyncMcpToolCallbackProvider.builder()
                .mcpClients(mcpSyncClient).build()
                .getToolCallbacks();
    }

    /**
     * 构建 Streamable HTTP 传输层，并按配置将 API 密钥放入请求头或查询参数。
     *
     * @param sseConfig   MCP 服务配置
     * @param baseUri     基础地址
     * @param sseEndpoint 端点
     * @return io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport
     * @Description: 适配 API 密钥位于 header 或 query 的两种鉴权方式
     * @Author: 陈世流
     * @Date: 2026/11/28 16:30
     */
    private HttpClientStreamableHttpTransport buildStreamableHttpTransport(AiAgentConfigTableVO.Module.ChatModel.ToolMcp.SSEServerParameters sseConfig,
                                                                           String baseUri, String sseEndpoint) {
        String apiKey = sseConfig.getApiKey();
        // 没有配置 API 密钥，直接使用原始端点
        if (StringUtils.isBlank(apiKey)) {
            return HttpClientStreamableHttpTransport.builder(baseUri)
                    .endpoint(sseEndpoint)
                    .build();
        }

        // 默认将密钥放入请求头，与历史行为保持一致
        McpApiKeyLocation apiKeyLocation = sseConfig.getApiKeyLocation() == null
                ? McpApiKeyLocation.HEADER : sseConfig.getApiKeyLocation();

        return switch (apiKeyLocation) {
            case HEADER -> {
                String headerName = StringUtils.defaultIfBlank(sseConfig.getAuthorizationHeaderName(), DEFAULT_AUTHORIZATION_HEADER);
                String prefix = sseConfig.getApiKeyPrefix() == null ? DEFAULT_API_KEY_PREFIX : sseConfig.getApiKeyPrefix();
                yield HttpClientStreamableHttpTransport.builder(baseUri)
                        .endpoint(sseEndpoint)
                        .requestBuilder(HttpRequest.newBuilder().header(headerName, prefix + apiKey))
                        .build();
            }
            case QUERY -> {
                String queryParam = StringUtils.defaultIfBlank(sseConfig.getApiKeyQueryParam(), DEFAULT_API_KEY_QUERY_PARAM);
                // query 模式的密钥默认不加前缀
                String prefix = sseConfig.getApiKeyPrefix() == null ? "" : sseConfig.getApiKeyPrefix();
                yield HttpClientStreamableHttpTransport.builder(baseUri)
                        .endpoint(appendQueryParameter(sseEndpoint, queryParam, prefix + apiKey))
                        .build();
            }
        };
    }

    /**
     * 将查询参数追加到端点中；若端点已存在同名参数则替换其值。
     *
     * <p>例如：端点 {@code /v2/ai_search/mcp/sse?api_key=} 追加后为
     * {@code /v2/ai_search/mcp/sse?api_key=xxx}。</p>
     *
     * @param endpoint   原始端点
     * @param paramName  参数名
     * @param paramValue 参数值（会进行 URL 编码）
     * @return 带查询参数的端点
     */
    private static String appendQueryParameter(String endpoint, String paramName, String paramValue) {
        String encodedValue = URLEncoder.encode(paramValue, StandardCharsets.UTF_8);

        int queryIndex = endpoint.indexOf('?');
        if (queryIndex < 0) {
            return endpoint + "?" + paramName + "=" + encodedValue;
        }

        String path = endpoint.substring(0, queryIndex);
        StringBuilder query = new StringBuilder();
        boolean replaced = false;
        for (String pair : endpoint.substring(queryIndex + 1).split("&", -1)) {
            if (pair.isEmpty()) {
                continue;
            }
            if (!query.isEmpty()) {
                query.append('&');
            }
            int equalIndex = pair.indexOf('=');
            String name = equalIndex < 0 ? pair : pair.substring(0, equalIndex);
            if (!replaced && paramName.equals(name)) {
                query.append(paramName).append('=').append(encodedValue);
                replaced = true;
            } else {
                query.append(pair);
            }
        }

        if (!replaced) {
            if (!query.isEmpty()) {
                query.append('&');
            }
            query.append(paramName).append('=').append(encodedValue);
        }
        return path + "?" + query;
    }

    /**
     * 获取异常链中最底层的原因描述，便于定位 MCP 初始化失败的具体原因。
     */
    private static String rootCauseMessage(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return StringUtils.defaultIfBlank(cause.getMessage(), cause.getClass().getSimpleName());
    }
}
