package cn.csl.api.dto.request.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 创建会话请求
 */
@Data
@Schema(description = "创建会话请求")
public class CreateSessionRequest {
    /**
     * 智能体ID
     */
    @Schema(description = "智能体ID")
    private String agentId;

    /**
     * 会话标题（可选；为空时由首条用户消息自动生成）
     */
    @Schema(description = "会话标题，可选；为空时由首条用户消息自动生成")
    private String title;

}
