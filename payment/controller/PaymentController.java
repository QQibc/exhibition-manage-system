package com.enterprise.exhibition.payment.controller;

import com.enterprise.exhibition.common.annotation.OperLog;
import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.common.util.ExcelExportUtil;
import com.enterprise.exhibition.payment.dto.PaymentPageQueryDTO;
import com.enterprise.exhibition.payment.dto.PaymentSaveDTO;
import com.enterprise.exhibition.payment.dto.PaymentStatusDTO;
import com.enterprise.exhibition.payment.dto.PaymentUpdateDTO;
import com.enterprise.exhibition.payment.excel.PaymentExcelData;
import com.enterprise.exhibition.payment.service.PaymentService;
import com.enterprise.exhibition.payment.vo.PaymentVO;
import com.enterprise.exhibition.payment.vo.PaymentWarningStatsVO;
import com.enterprise.exhibition.payment.vo.PaymentWarningVO;
import com.enterprise.exhibition.payment.vo.WarningTrendVO;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/payment")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/page")
    public ApiResult<PageResult<PaymentVO>> page(@RequestBody PaymentPageQueryDTO queryDTO) {
        return ApiResult.success(paymentService.page(queryDTO));
    }

    @GetMapping("/{id}")
    public ApiResult<PaymentVO> detail(@PathVariable Long id) {
        return ApiResult.success(paymentService.detail(id));
    }

    @PostMapping
    @OperLog(module = "收款管理", type = "CREATE", description = "新增收款记录")
    public ApiResult<Void> save(@Valid @RequestBody PaymentSaveDTO saveDTO) {
        paymentService.save(saveDTO);
        return ApiResult.success(null);
    }

    @PutMapping
    @OperLog(module = "收款管理", type = "UPDATE", description = "修改收款记录")
    public ApiResult<Void> update(@Valid @RequestBody PaymentUpdateDTO updateDTO) {
        paymentService.update(updateDTO);
        return ApiResult.success(null);
    }

    @DeleteMapping("/{id}")
    @OperLog(module = "收款管理", type = "DELETE", description = "删除收款记录")
    public ApiResult<Void> delete(@PathVariable Long id) {
        paymentService.delete(id);
        return ApiResult.success(null);
    }

    @PutMapping("/{id}/status")
    @OperLog(module = "收款管理", type = "UPDATE", description = "更新收款状态")
    public ApiResult<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody PaymentStatusDTO statusDTO) {
        paymentService.updateStatus(id, statusDTO);
        return ApiResult.success(null);
    }

    /**
     * 获取收款预警统计信息
     */
    @GetMapping("/warning/stats")
    public ApiResult<PaymentWarningStatsVO> getWarningStats() {
        return ApiResult.success(paymentService.getWarningStats());
    }

    /**
     * 获取所有预警列表
     */
    @GetMapping("/warning/list")
    public ApiResult<List<PaymentWarningVO>> getWarningList() {
        return ApiResult.success(paymentService.getWarningList());
    }

    /**
     * 生成催款话术
     */
    @GetMapping("/{id}/collection-script")
    public ApiResult<String> generateCollectionScript(@PathVariable Long id) {
        return ApiResult.success(paymentService.generateCollectionScript(id));
    }

    @GetMapping("/export")
    @OperLog(module = "收款管理", type = "EXPORT", description = "导出收款数据")
    public void exportExcel(HttpServletResponse response) throws IOException {
        ExcelExportUtil.export(response, "收款数据", "收款数据",
                PaymentExcelData.class, paymentService.getExportData());
    }

    @GetMapping("/template")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        ExcelExportUtil.exportTemplate(response, "收款导入模板", "收款数据", PaymentExcelData.class);
    }

    /**
     * 获取预警趋势数据
     */
    @GetMapping("/warning/trend")
    public ApiResult<List<WarningTrendVO>> getWarningTrend(@RequestParam(defaultValue = "7") int days) {
        return ApiResult.success(paymentService.getWarningTrend(days));
    }

    /**
     * 标记催款反馈
     */
    @PutMapping("/{id}/collection-action")
    @OperLog(module = "收款管理", type = "UPDATE", description = "标记催款反馈")
    public ApiResult<Void> markCollectionAction(@PathVariable Long id) {
        paymentService.markCollectionAction(id);
        return ApiResult.success(null);
    }

    /**
     * 获取收款统计信息
     */
    @GetMapping("/stats")
    public ApiResult<com.enterprise.exhibition.payment.vo.PaymentStatsVO> getPaymentStats() {
        return ApiResult.success(paymentService.getPaymentStats());
    }
}
