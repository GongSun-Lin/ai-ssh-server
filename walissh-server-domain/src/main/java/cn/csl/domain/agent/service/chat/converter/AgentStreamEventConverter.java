package cn.csl.domain.agent.service.chat.converter;

import cn.csl.domain.agent.model.valobj.AgentStreamEvent;
import cn.csl.domain.agent.model.valobj.enums.AgentEventType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.adk.events.Event;
import com.google.genai.types.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ADK Event -> 领域流式事件。
 */
public final class AgentStreamEventConverter {

    /**
     * 工具响应预览的最大长度。
     *
     * <p>工具回包可能是整段搜索结果或文件内容，原样放进领域事件会撑大 SSE 报文，
     * 也会随历史消息反复传输；这里只保留截断后的预览，完整回包仍随 ADK Event 落库。</p>
     */
    private static final int MAX_TOOL_RESPONSE_LENGTH = 2000;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();


    private AgentStreamEventConverter() {
    }

    public static List<AgentStreamEvent> convert(Event event) {
        return convert(event, false, false);
    }

    public static List<AgentStreamEvent> convert(Event event, boolean suppressFinalAggregatedText) {
        return convert(event, suppressFinalAggregatedText, false);
    }

    /**
     * @param suppressFinalAggregatedText    流式模式下，前端已经收到 partial 文本分片；
     *                                       ADK 为落库补发的“非 partial 聚合文本事件”不需要再次下发，
     *                                       否则前端会重复显示同一段回答
     * @param suppressFinalAggregatedThought 流式模式下，前端已经收到 partial 思考分片；
     *                                       聚合响应里随正文一起落库的完整思考不需要再次下发，
     *                                       否则实时气泡会重复追加思考内容
     */
    public static List<AgentStreamEvent> convert(Event event,
                                                 boolean suppressFinalAggregatedText,
                                                 boolean suppressFinalAggregatedThought) {
        if (event == null) {
            return List.of();
        }

        // 错误事件优先
        if (event.errorCode().isPresent() || event.errorMessage().isPresent()) {
            return List.of(AgentStreamEvent.builder()
                    .id(event.id())
                    .author(event.author())
                    .type(AgentEventType.ERROR)
                    .timestamp(event.timestamp())
                    .errorCode(event.errorCode().map(FinishReason::toString).orElse(null))
                    .errorMessage(event.errorMessage().orElse(null))
                    .build());
        }

        List<Part> parts = event.content()
                .flatMap(Content::parts)
                .orElse(List.of());

        // 思考 part 统一排在正文前：历史消息回放时，前端在收到正文 turnComplete 时才收尾气泡；
        // 思考若排在正文之后，会被拆成单独一条“仅包含思考内容”的消息
        List<Part> orderedParts = new ArrayList<>(parts.size());
        for (Part part : parts) {
            if (isThought(part)) {
                orderedParts.add(part);
            }
        }
        for (Part part : parts) {
            if (!isThought(part)) {
                orderedParts.add(part);
            }
        }

        boolean aggregatedTurn = !event.partial().orElse(false) && event.turnComplete().orElse(false);
        List<AgentStreamEvent> events = new ArrayList<>(orderedParts.size());

        for (Part part : orderedParts) {
            AgentEventType type = AgentEventType.typeOf(part);
            if (type == AgentEventType.EMPTY) {
                continue;
            }
            // 流式阶段已经下发过的同类型内容（正文/思考），聚合响应不再重复下发
            if (aggregatedTurn
                    && ((type == AgentEventType.TEXT && suppressFinalAggregatedText)
                    || (type == AgentEventType.THOUGHT && suppressFinalAggregatedThought))) {
                continue;
            }

            AgentStreamEvent.AgentStreamEventBuilder builder = AgentStreamEvent.builder()
                    .id(event.id())
                    .author(event.author())
                    .type(type)
                    .timestamp(event.timestamp())
                    .partial(event.partial().orElse(false))
                    .turnComplete(event.turnComplete().orElse(false))
                    .finalResponse(event.finalResponse());

            switch (type) {
                // 回答 || 思考内容
                case TEXT, THOUGHT -> builder.text(part.text().orElse(""));
                // 工具调用
                case TOOL_CALL -> {
                    FunctionCall call = part.functionCall().get();
                    builder.toolCallId(call.id().orElse(null))
                            .toolName(call.name().orElse(""))
                            .toolArgs(call.args().orElse(Map.of()));
                }
                // 工具调用响应
                case TOOL_RESPONSE -> {
                    FunctionResponse response = part.functionResponse().get();
                    builder.toolCallId(response.id().orElse(null))
                            .toolName(response.name().orElse(""));
                    // 工具回包可能包含整段搜索结果，只放截断预览；完整内容随 ADK Event 落库
                    response.response()
                            .map(AgentStreamEventConverter::toToolResponsePreview)
                            .ifPresent(builder::toolResponse);
                }
                // 图片/文件
                case MULTIMODAL -> {
                    part.inlineData()
                            .flatMap(Blob::mimeType)
                            .or(() -> part.fileData().flatMap(FileData::mimeType))
                            .ifPresent(builder::mimeType);
                    // fileData 携带文件引用地址，必须下发，前端才能回放/下载历史附件
                    part.fileData().flatMap(FileData::fileUri).ifPresent(builder::fileUri);
                }

                default -> { // CODE / ERROR / DONE / EMPTY;
                }
            }

            events.add(builder.build());
        }

        // 没有可下发的 part，但本轮结束：发一个 DONE，前端才能收尾
        if (events.isEmpty() && event.turnComplete().orElse(false)) {
            events.add(AgentStreamEvent.builder()
                    .id(event.id())
                    .author(event.author())
                    .type(AgentEventType.DONE)
                    .timestamp(event.timestamp())
                    .turnComplete(true)
                    .finalResponse(event.finalResponse())
                    .build());
        }
        return events;
    }

    /**
     * 工具回包 -> 可下发的预览文本。
     *
     * <p>序列化为 JSON 后按 {@link #MAX_TOOL_RESPONSE_LENGTH} 截断，避免大结果进入
     * SSE 和历史消息；序列化失败时退化为 {@link String#valueOf(Object)}，不影响主流程。</p>
     */
    private static String toToolResponsePreview(Map<String, Object> response) {
        if (response == null || response.isEmpty()) {
            return null;
        }
        String text;
        try {
            text = OBJECT_MAPPER.writeValueAsString(response);
        } catch (Exception e) {
            text = String.valueOf(response);
        }
        if (text == null) {
            return null;
        }
        return text.length() <= MAX_TOOL_RESPONSE_LENGTH
                ? text
                : text.substring(0, MAX_TOOL_RESPONSE_LENGTH) + "...";
    }


    private static boolean isThought(Part part) {
        return part.thought().orElse(false);
    }
}
