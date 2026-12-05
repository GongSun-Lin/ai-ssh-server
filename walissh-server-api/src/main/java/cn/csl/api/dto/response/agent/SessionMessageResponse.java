package cn.csl.api.dto.response.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * 会话详情中的一条消息
 */
@Data
@Schema(description = "会话消息")
public class SessionMessageResponse {
    @Schema(description = "会话内事件序号")
    private long eventSeq;

    @Schema(description = "消息作者：user 或智能体名")
    private String author;

    @Schema(description = "消息类型：text/thought/tool_call/tool_response/multimodal/code/error")
    private String type;

    @Schema(description = "文本内容")
    private String text;

    @Schema(description = "工具名")
    private String toolName;

    @Schema(description = "工具调用ID")
    private String toolCallId;

    @Schema(description = "工具参数")
    private Map<String, Object> toolArgs;

    @Schema(description = "多媒体 MIME 类型")
    private String mimeType;

    @Schema(description = "多媒体文件地址（fileData 才会有，inlineData 为空）")
    private String fileUri;

    @Schema(description = "事件时间戳（epoch 毫秒）")
    private long timestamp;

    @Schema(description = "是否流式增量")
    private boolean partial;

    @Schema(description = "本轮是否结束")
    private boolean turnComplete;
}
