package cn.csl.domain.user.model.valobj;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户重置密码命令。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResetPasswordCmd {
    /**
     * 旧密码
     */
    private String oldPassword;
    /**
     * 确认密码
     */
    private String checkPassword;
    /**
     * 新密码
     */
    private String newPassword;
}
