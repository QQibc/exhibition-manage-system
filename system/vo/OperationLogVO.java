package com.enterprise.exhibition.system.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志展示VO
 */
@Data
public class OperationLogVO {

    /** 日志ID */
    private Long id;

    /** 操作模块 */
    private String module;

    /** 操作类型 */
    private String operationType;

    /** 操作类型文本 */
    private String operationTypeText;

    /** 操作描述 */
    private String description;

    /** 请求方法 */
    private String method;

    /** 请求URL */
    private String requestUrl;

    /** 操作人 */
    private String operator;

    /** 操作人IP */
    private String operatorIp;

    /** 执行时长（毫秒） */
    private Long duration;

    /** 操作状态 */
    private String status;

    /** 操作状态文本 */
    private String statusText;

    /** 错误信息 */
    private String errorMsg;

    /** 创建时间 */
    private LocalDateTime createdTime;
}
