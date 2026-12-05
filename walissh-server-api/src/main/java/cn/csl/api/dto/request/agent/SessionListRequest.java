package cn.csl.api.dto.request.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 历史会话列表请求
 */
@Data
@Schema(description = "历史会话列表请求")
public class SessionListRequest {
    @Schema(description = "智能体ID")
    private String agentId;

    @Schema(description = "标题关键词，可选")
    private String keyword;

    @Schema(description = "页码，从 1 开始")
    private int page = 1;

    @Schema(description = "每页条数，最大 100")
    private int pageSize = 20;
}
