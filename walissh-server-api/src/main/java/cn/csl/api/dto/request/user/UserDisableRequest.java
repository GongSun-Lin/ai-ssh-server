package cn.csl.api.dto.request.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户禁用/启用请求 (管理员）
 */
@Data
@Schema(description = "用户禁用/启用请求")
public class UserDisableRequest implements Serializable {
    /**
     * id
     */
    @Schema(description = "用户 id")
    private Long id;

    @Serial
    private static final long serialVersionUID = 1L;
}
