package cn.csl.api.dto.response.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会话详情响应
 */
@Data
@Schema(description = "会话详情响应")
public class SessionDetailResponse {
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

    @Schema(description = "消息列表")
    private List<SessionMessageResponse> messages;
}
