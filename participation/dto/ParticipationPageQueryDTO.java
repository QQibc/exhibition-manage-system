package com.enterprise.exhibition.participation.dto;

import lombok.Data;

@Data
public class ParticipationPageQueryDTO {

    private Integer current = 1;

    private Integer size = 10;

    private String enterpriseName;

    private String exhibitionName;

    private String exhibitionType;

    private String status;
}
