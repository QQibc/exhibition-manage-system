package com.enterprise.exhibition.exhibition.dto;

import lombok.Data;

@Data
public class ExhibitionPageQueryDTO {

    private Integer current = 1;

    private Integer size = 10;

    private String keyword;

    private String type;

    private String status;
}
