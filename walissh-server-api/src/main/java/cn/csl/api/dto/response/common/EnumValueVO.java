package cn.csl.api.dto.response.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 枚举项封装（单个枚举值）
 *
 */
@Data
@Accessors(chain = true)
@Schema(description = "枚举项封装（单个枚举值）")
public class EnumValueVO {

    /**
     * 枚举项名称
     */
    @Schema(description = "枚举项名称")
    private String name;

    /**
     * 枚举项文本
     */
    @Schema(description = "枚举项文本")
    private String text;

    /**
     * 枚举项值（Integer 或 String）
     */
    @Schema(description = "枚举项值")
    private Object value;
}
