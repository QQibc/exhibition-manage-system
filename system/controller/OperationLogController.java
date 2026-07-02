package com.enterprise.exhibition.system.controller;

import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.system.dto.OperationLogQueryDTO;
import com.enterprise.exhibition.system.service.OperationLogService;
import com.enterprise.exhibition.system.vo.OperationLogVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志控制器
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/system/log")
public class OperationLogController {

    private final OperationLogService operationLogService;

    /**
     * 分页查询操作日志
     */
    @PostMapping("/page")
    public ApiResult<PageResult<OperationLogVO>> page(@RequestBody OperationLogQueryDTO queryDTO) {
        return ApiResult.success(operationLogService.page(queryDTO));
    }

    /**
     * 清空日志
     */
    @DeleteMapping("/clear")
    public ApiResult<Void> clear() {
        operationLogService.clear();
        return ApiResult.success(null);
    }
}
