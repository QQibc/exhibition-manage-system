package com.enterprise.exhibition.participation.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ParticipationVO {

    private Long id;

    private String enterpriseName;

    private String exhibitionName;

    private String boothArea;

    private String receivedAmount;

    private String receivableAmount;  // 应收金额

    private String paymentStatus;

    private String status;

    private String statusText;

    /** 展会时间（起止日期） */
    private String exhibitionTime;

    private String remark;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;
}
