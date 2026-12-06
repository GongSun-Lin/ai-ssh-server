package cn.csl.api.response;


import cn.csl.types.enums.common.ResponseCode;
import lombok.experimental.UtilityClass;

/**
 * 返回工具类
 *
 */
@UtilityClass
public class ResultUtils {

    /**
     * 成功
     *
     * @return
     */
    public static <T> BaseResponse<T> success() {
        return success(null);
    }

    /**
     * 成功
     *
     * @param data
     * @return
     */
    public static <T> BaseResponse<T> success(T data) {
        return success(data, ResponseCode.SUCCESS.getMessage());
    }

    /**
     * 成功
     *
     * @param data
     * @return
     */
    public static <T> BaseResponse<T> success(T data, String message) {
        return success(ResponseCode.SUCCESS.getCode(), data, message);
    }

    /**
     * 成功
     *
     * @param message
     * @return
     */
    public static <T> BaseResponse<T> successMessage(String message) {
        return success(ResponseCode.SUCCESS.getCode(), null, message);
    }

    /**
     * 成功
     *
     * @param code
     * @return
     */
    public static <T> BaseResponse<T> success(int code, String message) {
        return success(code, null, message);
    }

    /**
     * 成功
     *
     * @param data
     * @return
     */
    public static <T> BaseResponse<T> success(int code, T data, String message) {
        return new BaseResponse<>(code, data, message);
    }

    /**
     * 失败
     *
     * @param responseCode
     * @return
     */
    public static <T> BaseResponse<T> error(ResponseCode responseCode) {
        return error(responseCode.getCode(), responseCode.getMessage());
    }

    /**
     * 失败
     *
     * @return
     */
    public static <T> BaseResponse<T> error() {
        return error(ResponseCode.OPERATION_ERROR);
    }

    /**
     * 失败
     *
     * @return
     */
    public static <T> BaseResponse<T> error(String message) {
        return error(ResponseCode.OPERATION_ERROR.getCode(), message);
    }

    /**
     * 失败
     *
     * @param responseCode
     * @return
     */
    public static <T> BaseResponse<T> error(ResponseCode responseCode, String message) {
        return error(responseCode.getCode(), message);
    }

    /**
     * 失败
     *
     * @param code
     * @param message
     * @return
     */
    public static <T> BaseResponse<T> error(int code, String message) {
        return error(code, null, message);
    }

    /**
     * 失败
     *
     * @param code
     * @param message
     * @return
     */
    public static <T> BaseResponse<T> error(int code, T data, String message) {
        return new BaseResponse<>(code, data, message);
    }
}
