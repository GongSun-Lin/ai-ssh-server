package cn.csl.domain.agent.model.valobj;

import cn.csl.domain.agent.model.valobj.enums.AgentEventType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 智能体流式事件（领域对象）。
 * <p>与传输协议无关，trigger 层再映射成 SSE / WebSocket 等。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentStreamEvent {

    /** 事件 ID */
    private String id;

    /** 产生事件的智能体（多 Agent 场景用） */
    private String author;

    /** 事件类型 */
    private AgentEventType type;

    /** 事件时间戳 */
    private long timestamp;

    /** 是否流式增量 */
    private boolean partial;

    /** 本轮是否结束 */
    private boolean turnComplete;

    /** 是否最终回答 */
    private boolean finalResponse;

    /** TEXT / THOUGHT 的文本内容 */
    private String text;

    /** TOOL_CALL / TOOL_RESPONSE 的工具名 */
    private String toolName;

    /** 工具调用 ID */
    private String toolCallId;

    /** 工具调用参数（是否下发由上层决定） */
    private Map<String, Object> toolArgs;

    /** 工具调用响应 上限 2000 字展示，但不影响完整内容保留数据库 */
    private String toolResponse;

    /** MULTIMODAL 的 MIME 类型 */
    private String mimeType;

    /** MULTIMODAL 的文件地址（fileData 才有，inlineData 为 null） */
    private String fileUri;

    /** ERROR 错误码 */
    private String errorCode;

    /** ERROR 错误信息 */
    private String errorMessage;
}
