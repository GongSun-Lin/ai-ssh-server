package cn.csl.types.exception;


import cn.csl.types.enums.common.ResponseCode;

/**
 * 抛异常工具类
 *
 */
public class ThrowUtils {

    /**
     * 条件成立则抛异常
     *
     * @param condition
     * @param runtimeException
     */
    public static void throwIf(boolean condition, RuntimeException runtimeException) {
        if (condition) {
            thrown(runtimeException);
        }
    }

    /**
     * 条件成立则抛异常
     *
     * @param condition
     * @param responseCode
     */
    public static void throwIf(boolean condition, ResponseCode responseCode) {
        throwIf(condition, new BusinessException(responseCode));
    }

    /**
     * 条件成立则抛异常
     *
     * @param condition
     * @param message
     */
    public static void throwIf(boolean condition, String message) {
        throwIf(condition, new BusinessException(message));
    }

    /**
     * 条件成立则抛异常
     *
     * @param condition
     * @param responseCode
     * @param message
     */
    public static void throwIf(boolean condition, ResponseCode responseCode, String message) {
        throwIf(condition, new BusinessException(responseCode, message));
    }

    /**
     * 条件成立则抛异常
     *
     * @param condition
     * @param errorCode
     * @param message
     */
    public static void throwIf(boolean condition, int errorCode, String message) {
        throwIf(condition, new BusinessException(errorCode, message));
    }

    /**
     * @param runtimeException 抛出异常
     */
    public static void thrown(RuntimeException runtimeException) {
        throw runtimeException;
    }

    /**
     * @param responseCode 抛出异常
     */
    public static void thrown(ResponseCode responseCode) {
        thrown(new BusinessException(responseCode));
    }

    /**
     * @param responseCode
     * @param message   抛出异常
     */
    public static void thrown(ResponseCode responseCode, String message) {
        thrown(new BusinessException(responseCode, message));
    }

    /**
     * @param errorCode
     * @param message   抛出异常
     */
    public static void thrown(int errorCode, String message) {
        thrown(new BusinessException(errorCode, message));
    }

    /**
     * @param message 抛出异常
     */
    public static void thrown(String message) {
        thrown(new BusinessException(message));
    }

    /**
     * @param throwable 抛出异常
     */
    public static void thrown(Throwable throwable) {
        thrown(ResponseCode.PARAMS_ERROR.getMessage(), throwable);
    }

    /**
     * @param responseCode
     * @param throwable 抛出异常
     */
    public static void thrown(ResponseCode responseCode, Throwable throwable) {
        thrown(responseCode, responseCode.getMessage(), throwable);
    }

    /**
     * @param message
     * @param throwable 抛出异常
     */
    public static void thrown(String message, Throwable throwable) {
        thrown(ResponseCode.PARAMS_ERROR, message, throwable);
    }

    /**
     * @param responseCode
     * @param message
     * @param throwable 抛出异常
     */
    public static void thrown(ResponseCode responseCode, String message, Throwable throwable) {
        thrown(new BusinessException(responseCode, message, throwable));
    }
}
