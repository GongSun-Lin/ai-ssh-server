package cn.csl.domain.agent.service.armory.matter.patch;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.adk.models.BaseLlm;
import com.google.adk.models.BaseLlmConnection;
import com.google.adk.models.LlmRequest;
import com.google.adk.models.LlmResponse;
import com.google.adk.tools.BaseTool;
import com.google.genai.types.*;
import io.reactivex.rxjava3.core.Flowable;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * ADK {@link BaseLlm} 的 Spring AI 适配器（ADK 执行工具模式）。
 *
 * <p>官方 {@code google-adk-spring-ai} 的 {@code SpringAI} 适配器存在两个限制，导致 ADK
 * 的工具回调（如 {@code beforeToolCallback}）不会触发：
 * <ol>
 *     <li>Spring AI 2.1 之前未关闭内部工具执行（{@code internalToolExecutionEnabled} 默认 true），
 *     模型返回的 function call 会被 Spring AI 直接执行并循环，ADK 看不到工具调用；</li>
 *     <li>把 ADK 的 {@code functionResponse} 转回 Spring AI 消息时会直接丢弃，ADK 执行完工具后
 *     无法把结果回传给模型。</li>
 * </ol>
 *
 * <p>Spring AI 2.1 起 ChatModel 已不再内部执行工具；本适配器的作用是让工具调用回到 ADK 的流程
 * （从而触发 {@code beforeToolCallback}/{@code afterToolCallback}），并完整支持 functionResponse 到
 * Spring AI {@link ToolResponseMessage} 的转换。
 *
 * <p>仅在配置 {@code toolExecutionMode = ADK} 时使用；默认仍使用官方
 * {@code SpringAI} 适配器，保持原有能力。
 *
 * @Author 陈世流
 * @Date 2026/11/28 18:45
 */
@Slf4j
public class SpringAiLlm extends BaseLlm {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ChatModel chatModel;

    public SpringAiLlm(ChatModel chatModel) {
        super("spring-ai");
        this.chatModel = chatModel;
    }

    @Override
    public Flowable<LlmResponse> generateContent(LlmRequest llmRequest, boolean stream) {
        // 非流式
        if (!stream) {
            return Flowable.fromCallable(() -> {
                Prompt prompt = toPrompt(llmRequest);
                return toLlmResponse(chatModel.call(prompt));
            });
        }
        // 流式：partial chunk 只用于调用方流式展示；ADK 的 Runner 按契约不持久化
        // partial 事件。因此流结束后必须补一个 partial=false、携带完整内容的聚合响应，
        // 否则 AI 的思考过程和自然语言回答都不会写入 SessionService。
        return Flowable.defer(() -> {
            StringBuilder aggregatedText = new StringBuilder();
            StringBuilder aggregatedReasoning = new StringBuilder();
            AtomicBoolean toolCallEmitted = new AtomicBoolean(false);

            // Spring AI 2.x 的 ChatModel.stream 返回 Reactor Flux，需要适配成 RxJava Flowable
            Flowable<LlmResponse> chunks = Flowable.fromPublisher(chatModel.stream(toPrompt(llmRequest)))
                    .map(response -> toStreamingLlmResponse(
                            response, aggregatedText, aggregatedReasoning, toolCallEmitted));

            Flowable<LlmResponse> aggregated = Flowable.defer(() -> {
                if (toolCallEmitted.get()
                        || (aggregatedText.isEmpty() && aggregatedReasoning.isEmpty())) {
                    return Flowable.empty();
                }
                // 正文在前、思考在后：会话列表的 last_message 预览取的是 parts[0].text，
                // 正文放在首位能保证预览显示回答；领域转换器输出历史消息时会把
                // thought part 排到正文前，前端据此先渲染思考过程
                List<Part> parts = new ArrayList<>(2);
                if (!aggregatedText.isEmpty()) {
                    parts.add(Part.fromText(aggregatedText.toString()));
                }
                if (!aggregatedReasoning.isEmpty()) {
                    parts.add(Part.builder()
                            .text(aggregatedReasoning.toString())
                            .thought(true)
                            .build());
                }
                return Flowable.just(LlmResponse.builder()
                        .content(Content.builder()
                                .role("model")
                                .parts(parts)
                                .build())
                        .partial(false)
                        .turnComplete(true)
                        .build());
            });

            return chunks.concatWith(aggregated);
        });
    }

    @Override
    public BaseLlmConnection connect(LlmRequest llmRequest) {
        throw new UnsupportedOperationException("SpringAiLlm 暂不支持实时（live）连接");
    }

    /**
     * 将 ADK 的 LlmRequest 转换为 Spring AI 的 Prompt。
     *
     * <p>关键点：必须把 {@code functionResponse} 转成 {@link ToolResponseMessage}，
     * 否则模型看不到工具执行结果。
     */
    private Prompt toPrompt(LlmRequest llmRequest) {
        List<Message> messages = new ArrayList<>();

        // 系统提示词
        String systemInstruction = String.join("\n\n", llmRequest.getSystemInstructions());
        if (StringUtils.hasText(systemInstruction)) {
            messages.add(new SystemMessage(systemInstruction));
        }

        // 历史消息
        for (Content content : llmRequest.contents()) {
            String role = content.role().orElse("user");
            List<Part> parts = content.parts().orElse(List.of());
            if ("model".equalsIgnoreCase(role) || "assistant".equalsIgnoreCase(role)) {
                messages.add(toAssistantMessage(parts));
            } else {
                messages.addAll(toUserMessages(parts));
            }
        }

        return new Prompt(messages, toChatOptions(llmRequest));
    }

    /**
     * 转换 user 消息，functionResponse 会被转换为 {@link ToolResponseMessage}，
     * inlineData/fileData（图片、文件等）会被转换为 Spring AI {@link Media}。
     */
    private List<Message> toUserMessages(List<Part> parts) {
        List<Message> messages = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        List<Media> mediaList = new ArrayList<>();
        List<ToolResponseMessage.ToolResponse> toolResponses = new ArrayList<>();

        for (Part part : parts) {
            if (part.text().isPresent()) {
                text.append(part.text().get());
            } else if (part.functionResponse().isPresent()) {
                FunctionResponse functionResponse = part.functionResponse().get();
                toolResponses.add(new ToolResponseMessage.ToolResponse(
                        functionResponse.id().orElse(""),
                        functionResponse.name().orElse(""),
                        toJson(functionResponse.response().orElse(Map.of()))));
            } else if (part.inlineData().isPresent()) {
                // 内联数据（如 base64 图片字节），必须转换为 Media，否则多模态内容会丢失
                part.inlineData().flatMap(this::toMedia).ifPresent(mediaList::add);
            } else if (part.fileData().isPresent()) {
                // 文件 URI（如 gs://、https://），同样转换为 Media
                part.fileData().flatMap(this::toMedia).ifPresent(mediaList::add);
            }
        }

        if (!text.isEmpty() || !mediaList.isEmpty()) {
            UserMessage.Builder builder = UserMessage.builder();
            if (!text.isEmpty()) {
                builder.text(text.toString());
            }
            if (!mediaList.isEmpty()) {
                builder.media(mediaList);
            }
            messages.add(builder.build());
        }
        if (!toolResponses.isEmpty()) {
            // 工具结果必须单独作为 patch 消息返回，且要带上对应的 tool_call_id
            messages.add(ToolResponseMessage.builder().responses(toolResponses).build());
        }
        return messages;
    }

    /**
     * ADK 内联数据 -> Spring AI Media（支持 byte[] 图片等）。
     */
    private Optional<Media> toMedia(Blob blob) {
        return blob.data().map(bytes -> Media.builder()
                .mimeType(resolveMimeType(blob.mimeType().orElse(null)))
                .data(bytes)
                .build());
    }

    /**
     * ADK 文件 URI -> Spring AI Media（传字符串 URL，由 Spring AI 按远程图片/文件处理）。
     */
    private Optional<Media> toMedia(FileData fileData) {
        return fileData.fileUri().map(fileUri -> Media.builder()
                .mimeType(resolveMimeType(fileData.mimeType().orElse(null)))
                .data(fileUri)
                .build());
    }

    private MimeType resolveMimeType(String mimeType) {
        if (!StringUtils.hasText(mimeType)) {
            return MimeType.valueOf(MimeTypeUtils.APPLICATION_OCTET_STREAM_VALUE);
        }
        return MimeType.valueOf(mimeType);
    }

    /**
     * 转换 model 消息，functionCall 会被转换为 {@link AssistantMessage.ToolCall}。
     */
    private AssistantMessage toAssistantMessage(List<Part> parts) {
        StringBuilder text = new StringBuilder();
        List<AssistantMessage.ToolCall> toolCalls = new ArrayList<>();

        for (Part part : parts) {
            // 思考内容不回传给模型：DeepSeek 等 OpenAI 兼容服务的 reasoning_content
            // 只用于展示，放进请求历史会破坏上下文
            if (part.thought().orElse(false)) {
                continue;
            }
            if (part.text().isPresent()) {
                text.append(part.text().get());
            } else if (part.functionCall().isPresent()) {
                FunctionCall functionCall = part.functionCall().get();
                String id = functionCall.id().orElseGet(() -> "call_" + UUID.randomUUID());
                toolCalls.add(new AssistantMessage.ToolCall(
                        id,
                        "function",
                        functionCall.name().orElse(""),
                        toJson(functionCall.args().orElse(Map.of()))));
            }
        }

        if (toolCalls.isEmpty()) {
            return new AssistantMessage(text.toString());
        }
        return AssistantMessage.builder()
                .content(text.toString())
                .toolCalls(toolCalls)
                .build();
    }

    /**
     * 构造 Spring AI 请求选项。
     *
     * <p>Spring AI 2.1 起 ChatModel 不再内部执行工具，function call 会原样返回给 ADK，
     * 由 ADK 负责执行工具，因此这里只需要声明工具。
     */
    private ChatOptions toChatOptions(LlmRequest llmRequest) {
        // OpenAiChatModel.createRequest 会把 Prompt.options 强转为 OpenAiChatOptions，
        // 因此不能使用通用的 ToolCallingChatOptions.builder()（会构建出 DefaultToolCallingChatOptions）。
        // 优先从模型默认 options 派生，保留 model 等配置；否则退化为新的 OpenAiChatOptions。
        OpenAiChatOptions.Builder builder = chatModel.getOptions() instanceof OpenAiChatOptions defaults
                ? defaults.mutate()
                : OpenAiChatOptions.builder();

        List<ToolCallback> toolCallbacks = toToolCallbacks(llmRequest.tools());
        if (!toolCallbacks.isEmpty()) {
            builder.toolCallbacks(toolCallbacks);
        }

        llmRequest.config().ifPresent(config -> {
            config.temperature().ifPresent(value -> builder.temperature(value.doubleValue()));
            config.maxOutputTokens().ifPresent(builder::maxTokens);
            config.topP().ifPresent(value -> builder.topP(value.doubleValue()));
            config.topK().ifPresent(value -> builder.topK(value.intValue()));
            config.stopSequences()
                    .filter(sequences -> !sequences.isEmpty())
                    .ifPresent(builder::stopSequences);
        });

        return builder.build();
    }

    /**
     * 把 ADK 的工具声明转换为 Spring AI 的 ToolCallback。
     *
     * <p>Spring AI 2.1 起 ChatModel 不会内部执行工具，这里的 callback 只用于向模型声明工具；
     * 真正的执行由 ADK 调用 {@link BaseTool#runAsync} 完成。
     */
    private List<ToolCallback> toToolCallbacks(Map<String, BaseTool> tools) {
        List<ToolCallback> callbacks = new ArrayList<>();
        if (tools == null || tools.isEmpty()) {
            return callbacks;
        }

        for (BaseTool tool : tools.values()) {
            // 由 Spring AI ToolCallback 适配而来的工具，直接复用原始定义，避免 schema 信息损失
            if (tool instanceof SpringAiTool springAiTool) {
                callbacks.add(springAiTool.toolCallback());
                continue;
            }

            FunctionDeclaration declaration = tool.declaration().orElse(null);
            if (declaration == null) {
                continue;
            }

            Function<Map<String, Object>, String> function = args ->
                    toJson(tool.runAsync(args, null).blockingGet());

            FunctionToolCallback.Builder<Map<String, Object>, String> callbackBuilder =
                    FunctionToolCallback.builder(tool.name(), function)
                            .description(tool.description());

            declaration.parameters().ifPresent(parameters -> {
                callbackBuilder.inputType(Map.class);
                callbackBuilder.inputSchema(toJson(toSpringAiSchema(parameters)));
            });

            callbacks.add(callbackBuilder.build());
        }
        return callbacks;
    }

    /**
     * ADK Schema -> Spring AI 可接受的 JSON Schema Map。
     */
    private Map<String, Object> toSpringAiSchema(Schema schema) {
        Map<String, Object> json = new LinkedHashMap<>();
        schema.type().ifPresent(type -> json.put("type", type.knownEnum().name().toLowerCase()));
        schema.description().ifPresent(description -> json.put("description", description));

        schema.properties().ifPresent(properties -> {
            Map<String, Object> propertyJson = new LinkedHashMap<>();
            properties.forEach((name, value) -> propertyJson.put(name, toSpringAiSchema(value)));
            json.put("properties", propertyJson);
        });

        schema.required().ifPresent(required -> json.put("required", required));
        schema.items().ifPresent(items -> json.put("items", toSpringAiSchema(items)));
        schema.enum_().ifPresent(values -> json.put("enum", values));
        return json;
    }

    /**
     * Spring AI ChatResponse -> ADK LlmResponse，保留 function call 的 id，供工具执行与结果回传使用。
     */
    private LlmResponse toLlmResponse(ChatResponse chatResponse) {
        if (chatResponse == null || chatResponse.getResults().isEmpty()) {
            return LlmResponse.builder().build();
        }
        return LlmResponse.builder()
                .content(toContent(chatResponse.getResult().getOutput()))
                .turnComplete(true)
                .build();
    }

    /**
     * Spring AI AssistantMessage -> ADK Content（文本 + 工具调用）。
     */
    private Content toContent(AssistantMessage assistantMessage) {
        List<Part> parts = new ArrayList<>();

        // 正文在前：会话列表的 last_message 预览取 parts[0].text；
        // 领域转换器输出历史消息时会把 thought part 重新排到正文前
        if (StringUtils.hasText(assistantMessage.getText())) {
            parts.add(Part.fromText(assistantMessage.getText()));
        }

        // 思考内容：ADK 用 thought=true 标记，前端据此渲染思考过程；
        // ADK 构建 LLM 上下文时会过滤 thought part，不会回传给模型
        for (ReasoningPart reasoningPart : assistantMessage.getReasoning()) {
            if (StringUtils.hasLength(reasoningPart.text())) {
                parts.add(Part.builder()
                        .text(reasoningPart.text())
                        .thought(true)
                        .build());
            }
        }

        for (AssistantMessage.ToolCall toolCall : assistantMessage.getToolCalls()) {
            if (!"function".equals(toolCall.type())) {
                continue;
            }
            FunctionCall functionCall = FunctionCall.builder()
                    .id(toolCall.id())
                    .name(toolCall.name())
                    .args(parseJson(toolCall.arguments()))
                    .build();
            parts.add(Part.builder().functionCall(functionCall).build());
        }

        return Content.builder()
                .role("model")
                .parts(parts)
                .build();
    }

    /**
     * 提取 Spring AI 2.1 {@link AssistantMessage} 中的推理（思考）文本。
     *
     * <p>OpenAI 兼容服务返回的 {@code reasoning_content}/{@code reasoning} 会被 Spring AI
     * 映射为 {@link ReasoningPart}；流式 chunk 里每个 part 都是增量片段，直接拼接即为本
     * chunk 的思考内容。用 {@code hasLength} 而不是 {@code hasText}，因为思考增量可能只是
     * 一个空格或换行。</p>
     */
    private String reasoningText(AssistantMessage assistantMessage) {
        return assistantMessage.getReasoning().stream()
                .map(ReasoningPart::text)
                .filter(StringUtils::hasLength)
                .collect(Collectors.joining());
    }

    /**
     * Spring AI 流式 chunk -> ADK LlmResponse。
     *
     * <p>ADK 用两个标记驱动流式：
     * <ul>
     *     <li>{@code partial=true}：文本增量，下游按顺序拼接；</li>
     *     <li>{@code turnComplete=true}：本轮结束（最后一个 chunk）。</li>
     * </ul>
     *
     * <p>工具调用必须作为<b>完整响应</b>（partial=false）交给 ADK，
     * 否则 ADK 无法拿到完整参数执行工具。</p>
     */
    private LlmResponse toStreamingLlmResponse(ChatResponse chatResponse,
                                               StringBuilder aggregatedText,
                                               StringBuilder aggregatedReasoning,
                                               AtomicBoolean toolCallEmitted) {
        if (chatResponse == null || chatResponse.getResults().isEmpty()) {
            // 没有结果
            return LlmResponse.builder().build();
        }
        Generation generation = chatResponse.getResult();
        AssistantMessage assistantMessage = generation.getOutput();
        boolean hasText = StringUtils.hasText(assistantMessage.getText());
        boolean hasToolCalls = !assistantMessage.getToolCalls().isEmpty();
        // Spring AI 2.1 把 OpenAI 兼容服务返回的 reasoning_content/reasoning 映射为
        // ReasoningPart；流式 chunk 里是增量文本，必须转成 thought part 下发，
        // 否则思考内容会被丢弃，前端只能等到最终回答才有内容
        String reasoning = reasoningText(assistantMessage);

        if (hasToolCalls) {
            // 工具调用必须是完整响应；把此前流式累积的文本一起带上，避免前导文本丢失
            toolCallEmitted.set(true);
            Content content = toContent(assistantMessage);
            if (!aggregatedText.isEmpty()) {
                List<Part> parts = new ArrayList<>();
                parts.add(Part.fromText(aggregatedText.toString()));
                content.parts().ifPresent(parts::addAll);
                content = Content.builder().role("model").parts(parts).build();
            }
            return LlmResponse.builder()
                    .content(content)
                    .partial(false)
                    .turnComplete(true)
                    .build();
        }

        if (hasText || StringUtils.hasLength(reasoning)) {
            List<Part> parts = new ArrayList<>(2);
            // 思考增量：ADK 事件里是 thought part，下游转换为 THOUGHT 流式事件；
            // 同时累加，流结束后随聚合响应落库，历史会话才能回放思考过程
            if (StringUtils.hasLength(reasoning)) {
                aggregatedReasoning.append(reasoning);
                parts.add(Part.builder()
                        .text(reasoning)
                        .thought(true)
                        .build());
            }
            if (hasText) {
                // 文本增量：只用于流式展示，由 Runner 之后补的聚合响应负责落库
                aggregatedText.append(assistantMessage.getText());
                parts.add(Part.fromText(assistantMessage.getText()));
            }
            return LlmResponse.builder()
                    .content(Content.builder()
                            .role("model")
                            .parts(parts)
                            .build())
                    .partial(true)
                    .turnComplete(false)
                    .build();
        }

        // 只有 finishReason、没有 text/tool call/reasoning 的 chunk：忽略；
        // 流结束后的聚合响应会携带完整文本
        return LlmResponse.builder().build();
    }

    private Map<String, Object> parseJson(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return OBJECT_MAPPER.readValue(json, MAP_TYPE);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String toJson(Object value) {
        try {
            return OBJECT_MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("JSON 序列化失败", e);
        }
    }
}
