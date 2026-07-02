package com.enterprise.exhibition.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.system.dto.OperationLogQueryDTO;
import com.enterprise.exhibition.system.entity.OperationLog;
import com.enterprise.exhibition.system.mapper.OperationLogMapper;
import com.enterprise.exhibition.system.service.OperationLogService;
import com.enterprise.exhibition.system.vo.OperationLogVO;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 操作日志服务实现类
 */
@Service
@RequiredArgsConstructor
public class OperationLogServiceImpl implements OperationLogService {

    private final OperationLogMapper operationLogMapper;

    @Override
    public PageResult<OperationLogVO> page(OperationLogQueryDTO queryDTO) {
        Page<OperationLog> page = new Page<>(queryDTO.getCurrent(), queryDTO.getSize());

        LambdaQueryWrapper<OperationLog> queryWrapper = new LambdaQueryWrapper<>();

        // 模块筛选
        if (StringUtils.hasText(queryDTO.getModule())) {
            queryWrapper.eq(OperationLog::getModule, queryDTO.getModule());
        }

        // 操作类型筛选
        if (StringUtils.hasText(queryDTO.getOperationType())) {
            queryWrapper.eq(OperationLog::getOperationType, queryDTO.getOperationType());
        }

        // 操作人筛选
        if (StringUtils.hasText(queryDTO.getOperator())) {
            queryWrapper.like(OperationLog::getOperator, queryDTO.getOperator());
        }

        // 状态筛选
        if (StringUtils.hasText(queryDTO.getStatus())) {
            queryWrapper.eq(OperationLog::getStatus, queryDTO.getStatus());
        }

        // 时间范围筛选
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        if (StringUtils.hasText(queryDTO.getStartTime())) {
            LocalDateTime startTime = LocalDateTime.parse(queryDTO.getStartTime(), formatter);
            queryWrapper.ge(OperationLog::getCreatedTime, startTime);
        }
        if (StringUtils.hasText(queryDTO.getEndTime())) {
            LocalDateTime endTime = LocalDateTime.parse(queryDTO.getEndTime(), formatter);
            queryWrapper.le(OperationLog::getCreatedTime, endTime);
        }

        // 按创建时间倒序
        queryWrapper.orderByDesc(OperationLog::getCreatedTime);

        Page<OperationLog> resultPage = operationLogMapper.selectPage(page, queryWrapper);

        List<OperationLogVO> voList = resultPage.getRecords().stream()
                .map(this::toVO)
                .toList();

        return PageResult.of(voList, resultPage.getTotal(), resultPage.getSize(), resultPage.getCurrent());
    }

    @Override
    @Async
    public void save(OperationLog log) {
        if (log.getCreatedTime() == null) {
            log.setCreatedTime(LocalDateTime.now());
        }
        operationLogMapper.insert(log);
    }

    @Override
    public void clear() {
        operationLogMapper.delete(null);
    }

    /**
     * 实体转VO
     */
    private OperationLogVO toVO(OperationLog log) {
        OperationLogVO vo = new OperationLogVO();
        vo.setId(log.getId());
        vo.setModule(log.getModule());
        vo.setOperationType(log.getOperationType());
        vo.setOperationTypeText(resolveOperationTypeText(log.getOperationType()));
        vo.setDescription(log.getDescription());
        vo.setMethod(log.getMethod());
        vo.setRequestUrl(log.getRequestUrl());
        vo.setOperator(log.getOperator());
        vo.setOperatorIp(log.getOperatorIp());
        vo.setDuration(log.getDuration());
        vo.setStatus(log.getStatus());
        vo.setStatusText("SUCCESS".equals(log.getStatus()) ? "成功" : "失败");
        vo.setErrorMsg(log.getErrorMsg());
        vo.setCreatedTime(log.getCreatedTime());
        return vo;
    }

    /**
     * 解析操作类型文本
     */
    private String resolveOperationTypeText(String operationType) {
        if (operationType == null) return "";
        return switch (operationType) {
            case "CREATE" -> "新增";
            case "UPDATE" -> "修改";
            case "DELETE" -> "删除";
            case "QUERY" -> "查询";
            case "EXPORT" -> "导出";
            case "IMPORT" -> "导入";
            case "LOGIN" -> "登录";
            case "LOGOUT" -> "登出";
            default -> operationType;
        };
    }
}
