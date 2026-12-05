package cn.csl.api.dto.response.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 对话响应
 */
@Data
@Schema(description = "对话响应")
public class ChatResponse {
    /**
     * 响应内容
     */
    @Schema(description = "响应内容")
    private String content;

}
