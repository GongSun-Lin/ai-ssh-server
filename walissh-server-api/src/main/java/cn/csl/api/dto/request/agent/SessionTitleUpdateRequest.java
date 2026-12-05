package cn.csl.api.dto.request.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 修改会话标题请求
 */
@Data
@Schema(description = "修改会话标题请求")
public class SessionTitleUpdateRequest {
    @Schema(description = "智能体ID")
    private String agentId;

    @Schema(description = "会话ID")
    private String sessionId;

    @Schema(description = "新标题，最长 255 字符")
    private String title;
}
