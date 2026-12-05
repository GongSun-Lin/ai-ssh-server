package cn.csl.test.api.tool;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;

import java.net.http.HttpRequest;
import java.time.Duration;

@Slf4j
public class SpringAiToolTest {

    private static final String API_KEY = "xxx";

    public static void main(String[] args) {
        OpenAIClient openAiClient = new OpenAIClientImpl(ClientOptions.builder()
                .baseUrl("https://api.deepseek.com/v1")
                .apiKey("xxx")
                .httpClient(SpringAiOpenAiHttpClient.builder().build())
                .build());

        ChatModel chatModel = OpenAiChatModel.builder()
                .openAiClient(openAiClient)
                .openAiClientAsync(openAiClient.async())
                .options(OpenAiChatOptions.builder()
                        .model("deepseek-flash")
                        .toolCallbacks(SyncMcpToolCallbackProvider.builder()
                                .mcpClients(streamableMcpClient()).build()
                                .getToolCallbacks())
                        .build())
                .build();

        String call = chatModel.call("你哪有哪些工具能力");

        log.info("测试结果:{}", call);
    }

    /**
     * 百度搜索MCP服务(url)；https://sai.baidu.com/zh/detail/e014c6ffd555697deabf00d058baf388
     * 百度搜索MCP服务(key)；https://console.bce.baidu.com/iam/?_=1753597622044#/iam/apikey/list
     */
    public static McpSyncClient streamableMcpClient() {
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder("https://appbuilder.baidu.com")
                .endpoint("/v2/ai_search/mcp")
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + API_KEY))
                .build();

        McpSyncClient mcpSyncClient = McpClient.sync(transport)
                .requestTimeout(Duration.ofMinutes(360))
                .initializationTimeout(Duration.ofSeconds(60))
                .build();
        try {
            McpSchema.InitializeResult initialize = mcpSyncClient.initialize();
            log.info("Tool Streamable HTTP MCP Initialized {}", initialize);
        } catch (Exception e) {
            for (Throwable t = e; t != null; t = t.getCause()) {
                log.error("MCP init cause -> {}", t.toString());
            }
        }

        return mcpSyncClient;
    }

}
