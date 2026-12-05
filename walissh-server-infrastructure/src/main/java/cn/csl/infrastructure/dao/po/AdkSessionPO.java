package cn.csl.infrastructure.dao.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * ADK 会话表
 * @TableName adk_session
 */
@TableName(value ="adk_session")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdkSessionPO implements Serializable {
    /**
     * 主键（雪花 ID）
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * ADK appName
     */
    private String appName;

    /**
     * ADK userId
     */
    private String userId;

    /**
     * ADK Session.id，UUID 或客户端指定
     */
    private String sessionId;

    /**
     * 会话标题；空表示未生成
     */
    private String title;

    /**
     * 标题来源：0-未生成 1-首条用户消息 2-LLM生成 3-用户修改
     */
    private Integer titleSource;

    /**
     * ADK Session.lastUpdateTime，epoch 毫秒（UTC），单调不减
     */
    private Long lastUpdateTimeMs;

    /**
     * 会话内事件序号计数器，append 时在行锁内自增
     */
    private Long nextEventSeq;

    /**
     * 写版本号，每次写 +1（诊断/未来 CAS 用）
     */
    private Long version;

    /**
     * 创建时间（仅供运维）
     */
    private LocalDateTime createTime;

    /**
     * 更新时间（仅供运维）
     */
    private LocalDateTime updateTime;

    /**
     * 会话级 state JSON（只含无前缀键；app:/user: 拆到全局状态表，temp: 丢弃）
     */
    private String state;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}