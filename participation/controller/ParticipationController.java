package com.enterprise.exhibition.participation.controller;

import com.enterprise.exhibition.common.annotation.OperLog;
import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.common.util.ExcelExportUtil;
import com.enterprise.exhibition.participation.dto.ParticipationPageQueryDTO;
import com.enterprise.exhibition.participation.dto.ParticipationSaveDTO;
import com.enterprise.exhibition.participation.dto.ParticipationStatusDTO;
import com.enterprise.exhibition.participation.dto.ParticipationUpdateDTO;
import com.enterprise.exhibition.participation.excel.ParticipationExcelData;
import com.enterprise.exhibition.participation.service.ParticipationService;
import com.enterprise.exhibition.participation.vo.ParticipationVO;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/participation")
public class ParticipationController {

    private final ParticipationService participationService;

    @PostMapping("/page")
    public ApiResult<PageResult<ParticipationVO>> page(@RequestBody ParticipationPageQueryDTO queryDTO) {
        return ApiResult.success(participationService.page(queryDTO));
    }

    @GetMapping("/{id}")
    public ApiResult<ParticipationVO> detail(@PathVariable Long id) {
        return ApiResult.success(participationService.detail(id));
    }

    @PostMapping
    @OperLog(module = "参展管理", type = "CREATE", description = "新增参展记录")
    public ApiResult<Void> save(@Valid @RequestBody ParticipationSaveDTO saveDTO) {
        participationService.save(saveDTO);
        return ApiResult.success(null);
    }

    @PutMapping
    @OperLog(module = "参展管理", type = "UPDATE", description = "修改参展记录")
    public ApiResult<Void> update(@Valid @RequestBody ParticipationUpdateDTO updateDTO) {
        participationService.update(updateDTO);
        return ApiResult.success(null);
    }

    @DeleteMapping("/{id}")
    @OperLog(module = "参展管理", type = "DELETE", description = "删除参展记录")
    public ApiResult<Void> delete(@PathVariable Long id) {
        participationService.delete(id);
        return ApiResult.success(null);
    }

    @PutMapping("/{id}/status")
    @OperLog(module = "参展管理", type = "UPDATE", description = "更新参展状态")
    public ApiResult<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody ParticipationStatusDTO statusDTO) {
        participationService.updateStatus(id, statusDTO);
        return ApiResult.success(null);
    }

    @GetMapping("/export")
    @OperLog(module = "参展管理", type = "EXPORT", description = "导出参展数据")
    public void exportExcel(HttpServletResponse response) throws IOException {
        ExcelExportUtil.export(response, "参展数据", "参展数据",
                ParticipationExcelData.class, participationService.getExportData());
    }

    @GetMapping("/template")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        ExcelExportUtil.exportTemplate(response, "参展导入模板", "参展数据", ParticipationExcelData.class);
    }
}
