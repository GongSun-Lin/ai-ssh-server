package cn.csl.api.dto.response.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 历史会话列表项
 */
@Data
@Schema(description = "历史会话列表项")
public class SessionListItemResponse {
    @Schema(description = "会话ID")
    private String sessionId;

    @Schema(description = "会话标题")
    private String title;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "最后更新时间")
    private LocalDateTime lastUpdateTime;

    @Schema(description = "事件数量")
    private long eventCount;

    @Schema(description = "首条用户消息")
    private String firstUserMessage;

    @Schema(description = "最后一条文本消息")
    private String lastMessage;
}
