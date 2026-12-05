package cn.csl.api.dto.response.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 修改会话标题响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "修改会话标题响应")
public class SessionTitleUpdateResponse {
    @Schema(description = "会话ID")
    private String sessionId;

    @Schema(description = "新标题")
    private String title;
}
