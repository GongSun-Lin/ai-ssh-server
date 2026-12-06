package cn.csl.infrastructure.dao.po;

import cn.csl.domain.ssh.model.valobj.enums.YesNoEnum;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * SSH连接高级配置表
 * @TableName ssh_connection_config
 */
@TableName(value ="ssh_connection_config")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder(toBuilder = true)
public class SshConnectionConfigPO implements Serializable {
    /**
     * 自增主键
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 关联的连接ID
     */
    private String connectionId;

    /**
     * 连接超时时间(秒)
     */
    private Integer connectTimeout;

    /**
     * 保活间隔(秒)
     */
    private Integer keepaliveInterval;

    /**
     * 连接后执行的启动命令
     */
    private String startupCommand;

    /**
     * 是否压缩:0-否,1-是
     */
    private YesNoEnum compression;

    /**
     * 严格主机密钥检查:0-否,1-是
     */
    private YesNoEnum strictHostKeyCheck;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;

    /**
     * 已知主机密钥列表
     */
    private String knownHosts;

    @Serial
    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}