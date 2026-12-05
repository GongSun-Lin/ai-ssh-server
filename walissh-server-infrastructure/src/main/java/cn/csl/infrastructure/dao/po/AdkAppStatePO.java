package cn.csl.infrastructure.dao.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ADK 应用级全局状态
 * @TableName adk_app_state
 */
@TableName(value ="adk_app_state")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdkAppStatePO implements Serializable {
    /**
     * ADK appName（主键）
     */
    @TableId(value = "app_name", type = IdType.INPUT)
    private String appName;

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

    /**
     * app: 前缀键去掉前缀后的 JSON
     */
    private String state;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}