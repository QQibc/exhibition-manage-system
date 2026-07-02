package com.enterprise.exhibition.exhibition.controller;

import com.enterprise.exhibition.common.annotation.OperLog;
import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.common.util.ExcelExportUtil;
import com.enterprise.exhibition.exhibition.dto.ExhibitionPageQueryDTO;
import com.enterprise.exhibition.exhibition.dto.ExhibitionSaveDTO;
import com.enterprise.exhibition.exhibition.dto.ExhibitionStatusDTO;
import com.enterprise.exhibition.exhibition.dto.ExhibitionUpdateDTO;
import com.enterprise.exhibition.exhibition.excel.ExhibitionExcelData;
import com.enterprise.exhibition.exhibition.service.ExhibitionService;
import com.enterprise.exhibition.exhibition.vo.ExhibitionVO;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/exhibition")
public class ExhibitionController {

    private final ExhibitionService exhibitionService;

    @PostMapping("/page")
    public ApiResult<PageResult<ExhibitionVO>> page(@RequestBody ExhibitionPageQueryDTO queryDTO) {
        return ApiResult.success(exhibitionService.page(queryDTO));
    }

    /**
     * 获取展会列表（企业门户使用，支持按报名状态筛选）
     * @param registrationStatus 报名状态（可选）
     * @return 展会列表
     */
    @GetMapping("/list")
    public ApiResult<List<ExhibitionVO>> list(
            @RequestParam(required = false) String registrationStatus) {
        return ApiResult.success(exhibitionService.listByRegistrationStatus(registrationStatus));
    }

    @GetMapping("/{id}")
    public ApiResult<ExhibitionVO> detail(@PathVariable Long id) {
        return ApiResult.success(exhibitionService.detail(id));
    }

    @PostMapping
    @OperLog(module = "展会管理", type = "CREATE", description = "新增展会")
    public ApiResult<Void> save(@Valid @RequestBody ExhibitionSaveDTO saveDTO) {
        exhibitionService.save(saveDTO);
        return ApiResult.success(null);
    }

    @PutMapping
    @OperLog(module = "展会管理", type = "UPDATE", description = "修改展会")
    public ApiResult<Void> update(@Valid @RequestBody ExhibitionUpdateDTO updateDTO) {
        exhibitionService.update(updateDTO);
        return ApiResult.success(null);
    }

    @DeleteMapping("/{id}")
    @OperLog(module = "展会管理", type = "DELETE", description = "删除展会")
    public ApiResult<Void> delete(@PathVariable Long id) {
        exhibitionService.delete(id);
        return ApiResult.success(null);
    }

    @PutMapping("/{id}/status")
    @OperLog(module = "展会管理", type = "UPDATE", description = "更新展会状态")
    public ApiResult<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody ExhibitionStatusDTO statusDTO) {
        exhibitionService.updateStatus(id, statusDTO);
        return ApiResult.success(null);
    }

    @GetMapping("/export")
    @OperLog(module = "展会管理", type = "EXPORT", description = "导出展会数据")
    public void exportExcel(HttpServletResponse response) throws IOException {
        ExcelExportUtil.export(response, "展会数据", "展会数据",
                ExhibitionExcelData.class, exhibitionService.getExportData());
    }

    @GetMapping("/template")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        ExcelExportUtil.exportTemplate(response, "展会导入模板", "展会数据", ExhibitionExcelData.class);
    }

    /**
     * 获取历史展会列表
     */
    @PostMapping("/history/page")
    public ApiResult<PageResult<ExhibitionVO>> historyPage(@RequestBody ExhibitionPageQueryDTO queryDTO) {
        return ApiResult.success(exhibitionService.historyPage(queryDTO));
    }

    /**
     * 获取历史展会详情（包含参展企业信息）
     */
    @GetMapping("/history/{id}/detail")
    public ApiResult<ExhibitionVO> historyDetail(@PathVariable Long id) {
        return ApiResult.success(exhibitionService.historyDetail(id));
    }

    /**
     * 复制历史展会为新展会
     */
    @PostMapping("/copy/{id}")
    public ApiResult<Void> copyFromHistory(@PathVariable Long id, @Valid @RequestBody ExhibitionSaveDTO saveDTO) {
        exhibitionService.copyFromHistory(id, saveDTO);
        return ApiResult.success(null);
    }

    /**
     * 验证展会是否可以标记为完成
     */
    @GetMapping("/{id}/can-finish")
    public ApiResult<Boolean> canMarkAsFinished(@PathVariable Long id) {
        return ApiResult.success(exhibitionService.canMarkAsFinished(id));
    }

    /**
     * 获取未收齐款项的企业列表
     */
    @GetMapping("/{id}/unpaid-enterprises")
    public ApiResult<List<String>> getUnpaidEnterprises(@PathVariable Long id) {
        return ApiResult.success(exhibitionService.getUnpaidEnterprises(id));
    }
}
