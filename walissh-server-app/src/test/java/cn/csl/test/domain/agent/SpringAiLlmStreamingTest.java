package cn.csl.test.domain.agent;

import cn.csl.domain.agent.model.valobj.AgentStreamEvent;
import cn.csl.domain.agent.model.valobj.enums.AgentEventType;
import cn.csl.domain.agent.service.armory.matter.patch.SpringAiLlm;
import cn.csl.domain.agent.service.chat.converter.AgentStreamEventConverter;
import com.google.adk.events.Event;
import com.google.adk.models.LlmRequest;
import com.google.adk.models.LlmResponse;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证流式适配器会把 partial 文本聚合为一个 partial=false 的完整响应。
 * ADK Runner 只会持久化非 partial 事件；没有这个聚合响应，AI 回答不会落库。
 */
class SpringAiLlmStreamingTest {

    @Test
    void shouldEmitFinalAggregatedTextAfterPartialChunks() {
        ChatModel fakeChatModel = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                throw new UnsupportedOperationException("not used");
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                return Flux.just(
                        response("你", null),
                        response("好", null),
                        response("", "STOP"));
            }

            @Override
            public ChatOptions getOptions() {
                return OpenAiChatOptions.builder().build();
            }
        };

        SpringAiLlm llm = new SpringAiLlm(fakeChatModel);
        LlmRequest request = LlmRequest.builder()
                .contents(List.of(Content.builder()
                        .role("user")
                        .parts(List.of(Part.fromText("hi")))
                        .build()))
                .build();

        List<LlmResponse> responses = llm.generateContent(request, true)
                .toList()
                .blockingGet()
                .stream()
                .filter(response -> response.content().isPresent())
                .toList();

        assertThat(responses).hasSize(3);
        assertThat(responses.get(0).partial().orElse(false)).isTrue();
        assertThat(responses.get(1).partial().orElse(false)).isTrue();

        LlmResponse finalResponse = responses.get(2);
        assertThat(finalResponse.partial().orElse(false)).isFalse();
        assertThat(finalResponse.turnComplete().orElse(false)).isTrue();
        assertThat(finalResponse.content()
                .flatMap(Content::parts)
                .flatMap(parts -> parts.get(0).text())
                .orElse(null)).isEqualTo("你好");
    }

    @Test
    void shouldSuppressAggregatedTextInStreamingSseConversion() {
        Event finalEvent = Event.builder()
                .id("final-event")
                .author("onlyAgent")
                .content(Content.builder()
                        .role("model")
                        .parts(List.of(Part.fromText("你好，有什么可以帮你？")))
                        .build())
                .partial(false)
                .turnComplete(true)
                .build();

        // 流式模式：partial 分片已下发，聚合文本只用于落库，不再重复下发
        assertThat(AgentStreamEventConverter.convert(finalEvent, true))
                .extracting(AgentStreamEvent::getType)
                .containsExactly(AgentEventType.DONE);

        // 非流式模式：必须正常下发文本
        assertThat(AgentStreamEventConverter.convert(finalEvent, false))
                .extracting(AgentStreamEvent::getType)
                .containsExactly(AgentEventType.TEXT);
    }

    @Test
    void shouldAggregateReasoningIntoFinalResponse() {
        ChatModel fakeChatModel = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                throw new UnsupportedOperationException("not used");
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                return Flux.just(
                        reasoningResponse("先想"),
                        reasoningResponse("一下"),
                        response("答案", null),
                        response("", "STOP"));
            }

            @Override
            public ChatOptions getOptions() {
                return OpenAiChatOptions.builder().build();
            }
        };

        SpringAiLlm llm = new SpringAiLlm(fakeChatModel);
        LlmRequest request = LlmRequest.builder()
                .contents(List.of(Content.builder()
                        .role("user")
                        .parts(List.of(Part.fromText("hi")))
                        .build()))
                .build();

        List<LlmResponse> responses = llm.generateContent(request, true)
                .toList()
                .blockingGet()
                .stream()
                .filter(response -> response.content().isPresent())
                .toList();

        assertThat(responses).hasSize(4);
        assertThat(responses.get(0).partial().orElse(false)).isTrue();
        assertThat(responses.get(0).content().flatMap(Content::parts).orElse(List.of()).get(0)
                .thought().orElse(false)).isTrue();
        assertThat(responses.get(1).partial().orElse(false)).isTrue();

        LlmResponse finalResponse = responses.get(3);
        assertThat(finalResponse.partial().orElse(false)).isFalse();
        assertThat(finalResponse.turnComplete().orElse(false)).isTrue();

        List<Part> parts = finalResponse.content().flatMap(Content::parts).orElse(List.of());
        // 正文在前，保证会话列表 last_message 预览取 parts[0].text 时拿到的是回答
        assertThat(parts).hasSize(2);
        assertThat(parts.get(0).thought().orElse(false)).isFalse();
        assertThat(parts.get(0).text().orElse(null)).isEqualTo("答案");
        // 思考在后，随聚合响应落库
        assertThat(parts.get(1).thought().orElse(false)).isTrue();
        assertThat(parts.get(1).text().orElse(null)).isEqualTo("先想一下");
    }

    @Test
    void shouldEmitThoughtBeforeTextWhenConvertingStoredEvent() {
        Event storedEvent = Event.builder()
                .id("final-event")
                .author("onlyAgent")
                .content(Content.builder()
                        .role("model")
                        .parts(List.of(
                                Part.fromText("答案"),
                                Part.builder().text("先想一下").thought(true).build()))
                        .build())
                .partial(false)
                .turnComplete(true)
                .build();

        // 历史回放：思考必须排在正文前，前端才能在正文 turnComplete 时把两者收进同一个气泡
        assertThat(AgentStreamEventConverter.convert(storedEvent))
                .extracting(AgentStreamEvent::getType)
                .containsExactly(AgentEventType.THOUGHT, AgentEventType.TEXT);
        assertThat(AgentStreamEventConverter.convert(storedEvent).get(0).getText())
                .isEqualTo("先想一下");

        // 流式模式：正文和思考都已通过 partial 分片下发，聚合内容不再重复下发，仅收尾
        assertThat(AgentStreamEventConverter.convert(storedEvent, true, true))
                .extracting(AgentStreamEvent::getType)
                .containsExactly(AgentEventType.DONE);
    }

    private static ChatResponse reasoningResponse(String reasoning) {
        AssistantMessage message = AssistantMessage.builder()
                .reasoning(ReasoningPart.of(reasoning))
                .build();
        return new ChatResponse(List.of(new Generation(message, ChatGenerationMetadata.NULL)));
    }

    private static ChatResponse response(String text, String finishReason) {
        ChatGenerationMetadata metadata = finishReason == null
                ? ChatGenerationMetadata.NULL
                : ChatGenerationMetadata.builder().finishReason(finishReason).build();
        return new ChatResponse(List.of(
                new Generation(new AssistantMessage(text), metadata)));
    }
}
