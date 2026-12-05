package cn.csl.api.dto.request.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 会话详情请求
 */
@Data
@Schema(description = "会话详情请求")
public class SessionDetailRequest {
    @Schema(description = "智能体ID")
    private String agentId;

    @Schema(description = "会话ID")
    private String sessionId;
}
