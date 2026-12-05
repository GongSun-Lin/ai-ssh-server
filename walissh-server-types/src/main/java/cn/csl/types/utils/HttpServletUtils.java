package cn.csl.types.utils;

import jakarta.servlet.http.HttpServletRequest;
import lombok.experimental.UtilityClass;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;


/**
 * @Description: HttpServlet工具类
 */
@UtilityClass
public class HttpServletUtils {

    /**
     * @return javax.servlet.http.HttpServletRequest
     * @Description: 获取当前请求 一般在非控制层中使用，因为控制层可以直接在方法形参中注入 HttpServletRequest
     */
    public static HttpServletRequest getCurrentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            // 非 Web 请求上下文（定时任务、MQ 等）
            return null;
        }
        return ((ServletRequestAttributes) attributes).getRequest();
    }
}
