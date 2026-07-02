package com.enterprise.exhibition.system.service;

import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.system.dto.OperationLogQueryDTO;
import com.enterprise.exhibition.system.entity.OperationLog;
import com.enterprise.exhibition.system.vo.OperationLogVO;

/**
 * 操作日志服务接口
 */
public interface OperationLogService {

    /**
     * 分页查询操作日志
     */
    PageResult<OperationLogVO> page(OperationLogQueryDTO queryDTO);

    /**
     * 保存操作日志
     */
    void save(OperationLog log);

    /**
     * 清空日志
     */
    void clear();
}
