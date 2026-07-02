package com.enterprise.exhibition.exhibition.service;

import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.exhibition.dto.ExhibitionPageQueryDTO;
import com.enterprise.exhibition.exhibition.dto.ExhibitionSaveDTO;
import com.enterprise.exhibition.exhibition.dto.ExhibitionStatusDTO;
import com.enterprise.exhibition.exhibition.dto.ExhibitionUpdateDTO;
import com.enterprise.exhibition.exhibition.excel.ExhibitionExcelData;
import com.enterprise.exhibition.exhibition.vo.ExhibitionVO;

import java.util.List;

public interface ExhibitionService {

    PageResult<ExhibitionVO> page(ExhibitionPageQueryDTO queryDTO);

    ExhibitionVO detail(Long id);

    void save(ExhibitionSaveDTO saveDTO);

    void update(ExhibitionUpdateDTO updateDTO);

    void delete(Long id);

    void updateStatus(Long id, ExhibitionStatusDTO statusDTO);

    List<ExhibitionExcelData> getExportData();

    /**
     * 按报名状态获取展会列表（企业门户使用）
     * @param registrationStatus 报名状态，为空则返回全部
     * @return 展会VO列表
     */
    List<ExhibitionVO> listByRegistrationStatus(String registrationStatus);

    /**
     * 获取历史展会分页列表
     */
    PageResult<ExhibitionVO> historyPage(ExhibitionPageQueryDTO queryDTO);

    /**
     * 获取历史展会详情（包含参展企业信息）
     */
    ExhibitionVO historyDetail(Long id);

    /**
     * 复制历史展会为新展会
     */
    void copyFromHistory(Long historyId, ExhibitionSaveDTO saveDTO);

    /**
     * 验证展会是否可以标记为完成（检查收款状态）
     */
    boolean canMarkAsFinished(Long exhibitionId);

    /**
     * 获取未收齐款项的企业列表
     */
    List<String> getUnpaidEnterprises(Long exhibitionId);
}
