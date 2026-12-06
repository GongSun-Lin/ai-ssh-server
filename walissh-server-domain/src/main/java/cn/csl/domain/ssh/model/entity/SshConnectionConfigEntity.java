package cn.csl.domain.ssh.model.entity;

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
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder(toBuilder = true)
public class SshConnectionConfigEntity implements Serializable {
    /**
     * 主键
     */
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
    private static final long serialVersionUID = 1L;

    /**
     * 设置默认值
     */
    public SshConnectionConfigEntity withDefaults() {
        if (connectTimeout == null) {
            connectTimeout = 10;
        }
        if (keepaliveInterval == null) {
            keepaliveInterval = 60;
        }
        if (compression == null) {
            compression = YesNoEnum.NO;
        }
        if (strictHostKeyCheck == null) {
            strictHostKeyCheck = YesNoEnum.YES;
        }
        return this;
    }
}