package cn.csl.test.api.agent;

import cn.csl.domain.agent.service.armory.matter.patch.SpringAiLlm;
import cn.csl.domain.agent.service.armory.matter.patch.SpringAiTool;
import com.google.adk.agents.LlmAgent;
import com.google.adk.plugins.BasePlugin;
import com.google.adk.runner.InMemoryRunner;
import com.google.adk.sessions.Session;
import com.google.adk.tools.BaseTool;
import com.google.adk.tools.ToolContext;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import io.reactivex.rxjava3.core.Maybe;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 ADK 工具执行模式：
 * Spring AI ToolCallback 适配为 ADK BaseTool 后，ADK 的 beforeToolCallback 能够被触发，
 * 且工具结果能正确回传给模型。
 *
 * @Author 陈世流
 * @Date 2026/11/28 19:40
 */
class SpringAiToolCallbackTest {

    private static final String APP_NAME = "spring-ai-patch-test";
    private static final String USER_ID = "test-user";

    @Test
    void shouldTriggerBeforeToolCallbackAndReturnToolResponseToModel() {
        Function<Map<String, Object>, String> toolFunction = args -> "{\"temperature\":\"20℃\"}";
        ToolCallback toolCallback = FunctionToolCallback.builder("get_weather", toolFunction)
                .description("查询指定城市的天气")
                .inputType(Map.class)
                .inputSchema("""
                        {"type":"object","properties":{"city":{"type":"string","description":"城市名称"}},"required":["city"]}
                        """)
                .build();

        FakeChatModel chatModel = new FakeChatModel();
        RecordingPlugin plugin = new RecordingPlugin();

        LlmAgent agent = LlmAgent.builder()
                .name("weather-agent")
                .model(new SpringAiLlm(chatModel))
                .description("天气助手")
                .instruction("你可以调用工具查询天气")
                .tools(new SpringAiTool(toolCallback))
                .build();

        InMemoryRunner runner = new InMemoryRunner(agent, APP_NAME, List.of(plugin));
        Session session = runner.sessionService().createSession(APP_NAME, USER_ID).blockingGet();

        AtomicReference<String> finalText = new AtomicReference<>();
        runner.runAsync(USER_ID, session.id(), Content.fromParts(Part.fromText("北京天气怎么样？")))
                .blockingForEach(event -> {
                    if (event.finalResponse()) {
                        finalText.set(event.stringifyContent());
                    }
                });

        // 1. ADK 的 beforeToolCallback 被触发
        assertTrue(plugin.beforeCalled.get(), "beforeToolCallback 应当被调用");

        // 2. 模型被调用了两次：第一次返回工具调用，第二次携带工具结果
        assertEquals(2, chatModel.prompts.size(), "模型应当被调用两次");

        // 3. 第一次请求声明了工具回调；Spring AI 2.1 起 ChatModel 不再内部执行工具，交由 ADK 执行
        assertTrue(chatModel.prompts.get(0).getOptions() instanceof ToolCallingChatOptions);
        ToolCallingChatOptions options = (ToolCallingChatOptions) chatModel.prompts.get(0).getOptions();
        assertFalse(options.getToolCallbacks().isEmpty());

        // 4. 第二次请求包含 patch 消息，且 tool_call_id 与模型返回的一致
        ToolResponseMessage toolResponseMessage = chatModel.prompts.get(1).getInstructions().stream()
                .filter(ToolResponseMessage.class::isInstance)
                .map(ToolResponseMessage.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("第二次请求应当包含 ToolResponseMessage"));
        assertEquals("call_1", toolResponseMessage.getResponses().get(0).id());
        assertEquals("get_weather", toolResponseMessage.getResponses().get(0).name());
        assertTrue(toolResponseMessage.getResponses().get(0).responseData().contains("20℃"));

        // 5. 最终回答由模型在拿到工具结果后生成
        assertTrue(finalText.get() != null && finalText.get().contains("晴天"));
    }

    /**
     * 第一次调用返回工具调用，第二次返回最终文本。
     */
    private static class FakeChatModel implements ChatModel {

        private final List<Prompt> prompts = new ArrayList<>();

        @Override
        public ChatResponse call(Prompt prompt) {
            prompts.add(prompt);
            if (prompts.size() == 1) {
                AssistantMessage toolCallMessage = AssistantMessage.builder()
                        .content("")
                        .toolCalls(List.of(new AssistantMessage.ToolCall(
                                "call_1", "function", "get_weather", "{\"city\":\"北京\"}")))
                        .build();
                return new ChatResponse(List.of(new Generation(toolCallMessage)));
            }
            return new ChatResponse(List.of(new Generation(new AssistantMessage("今天北京晴天，气温 20℃。"))));
        }
    }

    /**
     * 记录 beforeToolCallback 是否被触发。
     */
    private static class RecordingPlugin extends BasePlugin {

        private final AtomicBoolean beforeCalled = new AtomicBoolean(false);

        private RecordingPlugin() {
            super("recording-plugin");
        }

        @Override
        public Maybe<Map<String, Object>> beforeToolCallback(
                BaseTool tool, Map<String, Object> toolArgs, ToolContext toolContext) {
            beforeCalled.set(true);
            assertEquals("get_weather", tool.name());
            assertEquals("北京", toolArgs.get("city"));
            return Maybe.empty();
        }
    }
}
