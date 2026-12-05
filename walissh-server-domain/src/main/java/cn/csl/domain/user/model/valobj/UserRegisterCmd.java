package cn.csl.domain.user.model.valobj;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户注册命令。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserRegisterCmd {

    /**
     * 账号
     */
    private String account;
    /**
     * 密码
     */
    private String password;
    /**
     * 确认密码
     */
    private String checkPassword;
    /**
     * 验证码
     */
    private String captcha;
}
