package com.enterprise.exhibition.venue.dto;

import lombok.Data;

import java.util.List;

/**
 * 展位预约请求DTO
 * 支持单展位（兼容旧调用）和多展位批量预约两种模式
 */
@Data
public class BoothReservationDTO {

    /** 展会ID */
    private Long exhibitionId;

    /** 单展位预约时使用的展位ID（兼容字段） */
    private Long boothId;

    /** 多展位批量预约时使用的展位ID列表 */
    private List<Long> boothIds;

    /** 企业名称 */
    private String enterpriseName;

    /** 联系人 */
    private String contactPerson;

    /** 联系电话 */
    private String contactPhone;

    /** 备注 */
    private String remark;
}
