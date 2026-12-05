package cn.csl.domain.user.adapter.port;

import cn.csl.domain.user.model.valobj.CaptchaResult;

/**
 * 图形验证码端口。
 */
public interface CaptchaPort {

    /**
     * 生成验证码并写入存储，返回图片内容
     *
     * @param sessionId 会话 id，用于关联验证码
     * @return 图片字节与 Content-Type
     */
    CaptchaResult generate(String sessionId);

    /**
     * 校验验证码，校验通过后立即失效
     *
     * @param sessionId 会话 id
     * @param input     用户输入
     */
    void verify(String sessionId, String input);
}
