package com.enterprise.exhibition.system.dto;

import lombok.Data;

/**
 * 操作日志查询DTO
 */
@Data
public class OperationLogQueryDTO {

    /** 当前页 */
    private Integer current = 1;

    /** 每页条数 */
    private Integer size = 10;

    /** 操作模块 */
    private String module;

    /** 操作类型 */
    private String operationType;

    /** 操作人 */
    private String operator;

    /** 操作状态 */
    private String status;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;
}
