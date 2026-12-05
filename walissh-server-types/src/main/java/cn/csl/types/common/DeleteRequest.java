package cn.csl.types.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 删除请求
 *

 */
@Data
@Schema(description = "删除请求")
public class DeleteRequest implements Serializable {

    /**
     * id
     */
    @Schema(description = "删除数据的 id")
    private Long id;

    private static final long serialVersionUID = 1L;
}
