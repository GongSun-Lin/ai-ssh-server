package cn.csl.api.dto.response.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 创建会话响应
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Schema(description = "创建会话响应")
public class CreateSessionResponse {
    /**
     * 会话 ID
     */
    @Schema(description = "会话 ID")
    private String sessionId;

    /**
     * 会话标题（可能为空，后续由首条用户消息自动生成）
     */
    @Schema(description = "会话标题")
    private String title;

}
