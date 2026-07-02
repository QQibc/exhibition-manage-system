package com.enterprise.exhibition.venue.controller;

import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.venue.entity.Booth;
import com.enterprise.exhibition.venue.service.BoothService;
import com.enterprise.exhibition.venue.vo.BoothVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 展位控制器
 * 提供展位信息查询接口
 */
@RestController
@RequestMapping("/api/booth")
public class BoothController {

    @Autowired
    private BoothService boothService;

    /**
     * 根据场馆ID获取展位列表（基础信息）
     * @param venueId 场馆ID
     * @return 展位列表
     */
    @GetMapping("/venue/{venueId}")
    public ApiResult<List<Booth>> listByVenue(@PathVariable Long venueId) {
        List<Booth> booths = boothService.listByVenueId(venueId);
        return ApiResult.success(booths);
    }

    /**
     * 根据展会ID获取展位列表（包含预约状态）
     * @param exhibitionId 展会ID
     * @return 展位VO列表
     */
    @GetMapping("/exhibition/{exhibitionId}")
    public ApiResult<List<BoothVO>> listByExhibition(@PathVariable Long exhibitionId) {
        List<BoothVO> booths = boothService.listByExhibitionId(exhibitionId);
        return ApiResult.success(booths);
    }

    /**
     * 获取展位详情
     * @param id 展位ID
     * @return 展位信息
     */
    @GetMapping("/{id}")
    public ApiResult<Booth> getDetail(@PathVariable Long id) {
        Booth booth = boothService.getById(id);
        if (booth == null) {
            return ApiResult.fail("展位不存在");
        }
        return ApiResult.success(booth);
    }
}
