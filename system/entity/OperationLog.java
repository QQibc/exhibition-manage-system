package com.enterprise.exhibition.system.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志实体类
 */
@Data
@TableName("operation_log")
public class OperationLog {

    /** 日志ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 操作模块 */
    private String module;

    /** 操作类型（CREATE/UPDATE/DELETE/QUERY/EXPORT） */
    private String operationType;

    /** 操作描述 */
    private String description;

    /** 请求方法 */
    private String method;

    /** 请求URL */
    private String requestUrl;

    /** 请求参数 */
    @TableField("request_params")
    private String requestParams;

    /** 响应结果 */
    @TableField("response_result")
    private String responseResult;

    /** 操作人 */
    private String operator;

    /** 操作人IP */
    @TableField("operator_ip")
    private String operatorIp;

    /** 执行时长（毫秒） */
    private Long duration;

    /** 操作状态（SUCCESS/FAIL） */
    private String status;

    /** 错误信息 */
    @TableField("error_msg")
    private String errorMsg;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdTime;
}
