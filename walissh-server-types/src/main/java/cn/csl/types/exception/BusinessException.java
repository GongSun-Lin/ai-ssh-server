package cn.csl.types.exception;

import cn.csl.types.enums.common.ResponseCode;
import lombok.Getter;

/**
 * 自定义业务异常类
 *
 */
@Getter
public class BusinessException extends RuntimeException {

    /**
     * 错误码
     */
    private final int code;

    public BusinessException(String message) {
        super(message);
        this.code = ResponseCode.PARAMS_ERROR.getCode();
    }

    public BusinessException(String message, Throwable throwable) {
        super(message, throwable);
        this.code = ResponseCode.PARAMS_ERROR.getCode();
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(ResponseCode responseCode) {
        super(responseCode.getMessage());
        this.code = responseCode.getCode();
    }

    public BusinessException(ResponseCode responseCode, String message) {
        super(message);
        this.code = responseCode.getCode();
    }

    public BusinessException(ResponseCode responseCode, String message, Throwable throwable) {
        super(message, throwable);
        this.code = responseCode.getCode();
    }

    public BusinessException(ResponseCode responseCode, Throwable throwable) {
        super(throwable);
        this.code = responseCode.getCode();
    }

    public BusinessException(Throwable throwable) {
        super(throwable);
        this.code = ResponseCode.PARAMS_ERROR.getCode();
    }

}
