package cn.csl.infrastructure.dao.po;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ADK 用户级全局状态
 *
 * @TableName adk_user_state
 */
@TableName(value = "adk_user_state")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdkUserStatePO implements Serializable {
    /**
     * ADK appName
     */
    private String appName;

    /**
     * ADK userId
     */
    private String userId;

    /**
     * user: 前缀键去掉前缀后的 JSON
     */
    private String state;

    /**
     * 写版本号
     */
    private Long version;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
