package com.enterprise.exhibition.payment.service;

import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.payment.dto.PaymentPageQueryDTO;
import com.enterprise.exhibition.payment.dto.PaymentSaveDTO;
import com.enterprise.exhibition.payment.dto.PaymentStatusDTO;
import com.enterprise.exhibition.payment.dto.PaymentUpdateDTO;
import com.enterprise.exhibition.payment.vo.PaymentVO;
import com.enterprise.exhibition.payment.vo.PaymentWarningStatsVO;
import com.enterprise.exhibition.payment.vo.PaymentWarningVO;
import com.enterprise.exhibition.payment.vo.WarningTrendVO;
import com.enterprise.exhibition.payment.excel.PaymentExcelData;
import com.enterprise.exhibition.payment.vo.PaymentStatsVO;

import java.util.List;

/**
 * 收款管理 Service 接口
 */
public interface PaymentService {

    /**
     * 分页查询收款记录
     */
    PageResult<PaymentVO> page(PaymentPageQueryDTO queryDTO);

    /**
     * 获取收款详情
     */
    PaymentVO detail(Long id);

    /**
     * 新增收款记录
     */
    Long save(PaymentSaveDTO saveDTO);

    /**
     * 修改收款记录
     */
    void update(PaymentUpdateDTO updateDTO);

    /**
     * 删除收款记录
     */
    void delete(Long id);

    /**
     * 更新收款状态
     */
    void updateStatus(Long id, PaymentStatusDTO statusDTO);

    /**
     * 获取所有预警列表
     */
    List<PaymentWarningVO> getWarningList();

    /**
     * 生成催款话术
     */
    String generateCollectionScript(Long id);

    /**
     * 标记催款反馈
     */
    void markCollectionAction(Long id);

    /**
     * 获取收款统计信息
     */
    PaymentStatsVO getPaymentStats();

    /**
     * 获取预警统计信息
     */
    PaymentWarningStatsVO getWarningStats();

    /**
     * 获取预警趋势数据
     */
    List<WarningTrendVO> getWarningTrend(int days);

    /**
     * 获取导出数据
     */
    List<PaymentExcelData> getExportData();

    /**
     * 根据企业名称和展会名称查询收款信息
     */
    PaymentVO findByEnterpriseAndExhibition(String enterpriseName, String exhibitionName);
}
