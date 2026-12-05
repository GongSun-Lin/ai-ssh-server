package cn.csl.infrastructure.dao.po;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * ADK Java 持久化元数据
 * @TableName adk_schema_metadata
 */
@TableName(value ="adk_schema_metadata")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdkSchemaMetadataPO implements Serializable {
    /**
     * 元数据键
     */
    @TableId
    private String metaKey;

    /**
     * 元数据值
     */
    private String metaValue;

    /**
     * 更新时间
     */
    private Date updateTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}