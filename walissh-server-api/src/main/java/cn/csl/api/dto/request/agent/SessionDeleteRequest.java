package cn.csl.api.dto.request.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 删除会话请求
 */
@Data
@Schema(description = "删除会话请求")
public class SessionDeleteRequest {
    @Schema(description = "智能体ID")
    private String agentId;

    @Schema(description = "会话ID")
    private String sessionId;
}
