package cn.csl.types.exception;

import cn.csl.types.enums.common.ResponseCode;
import lombok.Getter;

/**
 * 自定义智能体异常类
 *
 */
@Getter
public class AgentException extends RuntimeException {

    /**
     * 错误码
     */
    private final int code;

    public AgentException(String message) {
        super(message);
        this.code = ResponseCode.PARAMS_ERROR.getCode();
    }

    public AgentException(String message, Throwable throwable) {
        super(message, throwable);
        this.code = ResponseCode.PARAMS_ERROR.getCode();
    }

    public AgentException(int code, String message) {
        super(message);
        this.code = code;
    }

    public AgentException(ResponseCode responseCode) {
        super(responseCode.getMessage());
        this.code = responseCode.getCode();
    }

    public AgentException(ResponseCode responseCode, String message) {
        super(message);
        this.code = responseCode.getCode();
    }

    public AgentException(ResponseCode responseCode, String message, Throwable throwable) {
        super(message, throwable);
        this.code = responseCode.getCode();
    }

    public AgentException(ResponseCode responseCode, Throwable throwable) {
        super(throwable);
        this.code = responseCode.getCode();
    }

    public AgentException(Throwable throwable) {
        super(throwable);
        this.code = ResponseCode.PARAMS_ERROR.getCode();
    }

}
