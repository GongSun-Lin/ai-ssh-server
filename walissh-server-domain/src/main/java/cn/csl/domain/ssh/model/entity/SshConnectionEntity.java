package cn.csl.domain.ssh.model.entity;

import cn.csl.domain.ssh.model.valobj.enums.AuthTypeEnum;
import cn.csl.domain.ssh.model.valobj.enums.SshConnectionStatusEnum;
import cn.csl.domain.ssh.model.valobj.enums.YesNoEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.lang3.StringUtils;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * SSH连接配置实体
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder(toBuilder = true)
public class SshConnectionEntity implements Serializable {
    /**
     * 主键
     */
    private Long id;
    /**
     * 连接唯一标识(UUID)
     */
    private String connectionId;
    /**
     * 连接名称
     */
    private String connectionName;
    /**
     * 主机地址
     */
    private String host;
    /**
     * 端口号
     */
    private Integer port;
    /**
     * 用户名
     */
    private String username;
    /**
     * 认证类型:1-密码,2-私钥
     */
    private AuthTypeEnum authType;
    /**
     * 密码(加密存储)
     */
    private String password;
    /**
     * 私钥内容(加密存储)
     */
    private String privateKey;
    /**
     * 是否加密:0-否,1-是
     */
    private YesNoEnum encrypted;
    /**
     * 连接状态:0-未连接,1-已连接,2-连接中,3-连接失败
     */
    private SshConnectionStatusEnum status;
    /**
     * 用户ID
     */
    private String userId;
    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 校验必填字段
     */
    public void validate() {
        if (StringUtils.isBlank(connectionName)) {
            throw new IllegalArgumentException("连接名称不能为空");
        }
        if (StringUtils.isBlank(host)) {
            throw new IllegalArgumentException("主机地址不能为空");
        }
        if (port == null || port <= 0 || port > 65535) {
            throw new IllegalArgumentException("端口号不合法");
        }
        if (StringUtils.isBlank(username)) {
            throw new IllegalArgumentException("用户名不能为空");
        }
    }
}