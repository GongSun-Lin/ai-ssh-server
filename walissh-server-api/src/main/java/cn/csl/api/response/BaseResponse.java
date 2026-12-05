package cn.csl.api.response;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import cn.csl.types.enums.common.ResponseCode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.io.Serializable;

/**
 * 通用返回类
 *
 * @param <T>

 */
@Data
@AllArgsConstructor
@Schema(description = "通用返回类")
@JsonPropertyOrder({"code", "message", "data"})
public class BaseResponse<T> implements Serializable {

    /**
     * 状态码
     */
    @Schema(description = "状态码")
    private int code;

    /**
     * 数据
     */
    @Schema(description = "数据")
    private T data;

    /**
     * 提示信息
     */
    @Schema(description = "提示信息")
    private String message;

    public BaseResponse(int code, T data) {
        this(code, data, "");
    }

    public BaseResponse(ResponseCode responseCode) {
        this(responseCode.getCode(), null, responseCode.getMessage());
    }
}
