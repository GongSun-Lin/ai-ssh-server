package cn.csl.domain.agent.model.valobj;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 会话详情中的一条消息/事件片段。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentSessionMessageVO {
    private long eventSeq;
    private String author;
    /**
     * text / thought / tool_call / tool_response / multimodal / code / error
     */
    private String type;
    private String text;
    private String toolName;
    private String toolCallId;
    private Map<String, Object> toolArgs;
    private String mimeType;
    /**
     * 多媒体文件地址（fileData 才会有，inlineData 为空）
     */
    private String fileUri;
    private long timestamp;
    private boolean partial;
    private boolean turnComplete;
}
