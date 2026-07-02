package com.enterprise.exhibition.participation.service;

import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.participation.dto.ParticipationPageQueryDTO;
import com.enterprise.exhibition.participation.dto.ParticipationSaveDTO;
import com.enterprise.exhibition.participation.dto.ParticipationStatusDTO;
import com.enterprise.exhibition.participation.dto.ParticipationUpdateDTO;
import com.enterprise.exhibition.participation.excel.ParticipationExcelData;
import com.enterprise.exhibition.participation.vo.ParticipationVO;

import java.util.List;

public interface ParticipationService {

    PageResult<ParticipationVO> page(ParticipationPageQueryDTO queryDTO);

    ParticipationVO detail(Long id);

    void save(ParticipationSaveDTO saveDTO);

    void update(ParticipationUpdateDTO updateDTO);

    void delete(Long id);

    void updateStatus(Long id, ParticipationStatusDTO statusDTO);

    List<ParticipationExcelData> getExportData();
}
