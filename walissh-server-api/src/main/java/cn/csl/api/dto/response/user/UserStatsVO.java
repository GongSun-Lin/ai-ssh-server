package cn.csl.api.dto.response.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * 用户统计 VO。
 */
@Data
@Accessors(chain = true)
@Schema(description = "用户统计视图")
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserStatsVO {
    @Schema(description = "用户总数")
    private long total;
    @Schema(description = "活跃用户数")
    private long active;
    @Schema(description = "冻结用户数")
    private long frozen;
}