package cn.csl.api.dto.response.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 删除会话响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "删除会话响应")
public class SessionDeleteResponse {
    @Schema(description = "会话ID")
    private String sessionId;

    @Schema(description = "是否删除成功")
    private boolean deleted;
}
