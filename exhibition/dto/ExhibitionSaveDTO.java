package com.enterprise.exhibition.exhibition.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ExhibitionSaveDTO {

    @NotBlank(message = "展会名称不能为空")
    private String name;

    @NotBlank(message = "展会地点不能为空")
    private String location;

    private String type;

    private String targetArea;

    private String targetAmount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    @NotBlank(message = "展会状态不能为空")
    private String status;

    /** 后台备注（仅内部可见） */
    private String remark;

    /** 公网简介（公开门户详情页「关于本届展会」展示，与 remark 解耦） */
    private String description;

    /** 关联场馆ID */
    private Long venueId;

    /** 展会类型ID */
    private Long typeId;

    /** 轮播图地址 */
    private String bannerImage;

    /** 报名状态：OPEN/CLOSED/ENDED */
    private String registrationStatus;

    /** 报名截止日期 */
    private String registrationDeadline;
}
