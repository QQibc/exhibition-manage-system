package com.enterprise.exhibition.venue.controller;

import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.venue.entity.ExhibitionType;
import com.enterprise.exhibition.venue.service.ExhibitionTypeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 展会类型控制器
 * 提供展会类型查询接口
 */
@RestController
@RequestMapping("/api/exhibition-type")
public class ExhibitionTypeController {

    @Autowired
    private ExhibitionTypeService exhibitionTypeService;

    /**
     * 获取所有展会类型列表
     * @return 展会类型列表
     */
    @GetMapping("/list")
    public ApiResult<List<ExhibitionType>> list() {
        List<ExhibitionType> types = exhibitionTypeService.listAll();
        return ApiResult.success(types);
    }

    /**
     * 根据编码获取展会类型
     * @param code 类型编码
     * @return 展会类型
     */
    @GetMapping("/code/{code}")
    public ApiResult<ExhibitionType> getByCode(@PathVariable String code) {
        ExhibitionType type = exhibitionTypeService.getByCode(code);
        if (type == null) {
            return ApiResult.fail("展会类型不存在");
        }
        return ApiResult.success(type);
    }

    /**
     * 获取展会类型详情
     * @param id 类型ID
     * @return 展会类型
     */
    @GetMapping("/{id}")
    public ApiResult<ExhibitionType> getDetail(@PathVariable Long id) {
        ExhibitionType type = exhibitionTypeService.getById(id);
        if (type == null) {
            return ApiResult.fail("展会类型不存在");
        }
        return ApiResult.success(type);
    }
}
