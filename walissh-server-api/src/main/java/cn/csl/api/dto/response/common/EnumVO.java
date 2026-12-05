package cn.csl.api.dto.response.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * 枚举封装（一个枚举类）
 *
 */
@Data
@Accessors(chain = true)
@Schema(description = "枚举封装（一个枚举类）")
public class EnumVO {

    /**
     * 枚举类名
     */
    @Schema(description = "枚举类名")
    private String enumName;

    /**
     * 枚举项列表
     */
    @Schema(description = "枚举项列表")
    private List<EnumValueVO> enumValueList;
}
