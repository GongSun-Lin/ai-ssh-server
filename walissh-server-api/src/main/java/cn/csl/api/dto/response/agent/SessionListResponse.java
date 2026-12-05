package cn.csl.api.dto.response.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 历史会话分页响应
 */
@Data
@Schema(description = "历史会话分页响应")
public class SessionListResponse {
    @Schema(description = "总条数")
    private long total;

    @Schema(description = "页码")
    private int page;

    @Schema(description = "每页条数")
    private int pageSize;

    @Schema(description = "会话列表")
    private List<SessionListItemResponse> records;
}
