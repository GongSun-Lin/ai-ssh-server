package cn.csl.domain.user.model.valobj;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 验证码生成结果。
 */
@Getter
@AllArgsConstructor
public class CaptchaResult {

    /**
     * 验证码图片字节
     */
    private final byte[] imageBytes;

    /**
     * 图片 Content-Type
     */
    private final String contentType;
}
