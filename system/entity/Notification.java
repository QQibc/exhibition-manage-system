package com.enterprise.exhibition.system.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 系统通知待办实体
 */
@Data
@TableName("sys_notification")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接收用户ID */
    private Long userId;

    /** 分类: NOTICE(通知), MESSAGE(消息), TODO(待办) */
    private String category;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 业务类型: EXHIBITION, PAYMENT, PARTICIPATION */
    private String bizType;

    /** 关联业务ID */
    private Long bizId;

    /** 状态: UNREAD(未读), READ(已读), PROCESSED(已处理) */
    private String status;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
