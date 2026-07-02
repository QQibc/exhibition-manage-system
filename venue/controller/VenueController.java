package com.enterprise.exhibition.venue.controller;

import com.enterprise.exhibition.common.annotation.OperLog;
import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.venue.entity.Booth;
import com.enterprise.exhibition.venue.entity.Venue;
import com.enterprise.exhibition.venue.mapper.BoothMapper;
import com.enterprise.exhibition.venue.service.VenueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 场馆控制器
 * 提供场馆信息查询及合作场馆管理接口
 */
@RestController
@RequestMapping("/api/venue")
public class VenueController {

    @Autowired
    private VenueService venueService;

    @Autowired
    private BoothMapper boothMapper;

    /**
     * 获取所有场馆列表
     * @return 场馆列表
     */
    @GetMapping("/list")
    public ApiResult<List<Venue>> list() {
        List<Venue> venues = venueService.listAll();
        return ApiResult.success(venues);
    }

    /**
     * 根据类型获取场馆列表
     * @param type 场馆类型：DOMESTIC/OVERSEAS
     * @return 场馆列表
     */
    @GetMapping("/list/{type}")
    public ApiResult<List<Venue>> listByType(@PathVariable String type) {
        List<Venue> venues = venueService.listByType(type);
        return ApiResult.success(venues);
    }

    /**
     * 获取场馆详情
     * @param id 场馆ID
     * @return 场馆信息
     */
    @GetMapping("/{id}")
    public ApiResult<Venue> getDetail(@PathVariable Long id) {
        Venue venue = venueService.getDetail(id);
        if (venue == null) {
            return ApiResult.fail("场馆不存在");
        }
        return ApiResult.success(venue);
    }

    /**
     * 获取场馆的展位统计信息（总面积、总价格）
     * 用于新增展会时自动填写目标面积和目标收款
     */
    @GetMapping("/{id}/booth-stats")
    public ApiResult<Map<String, Object>> getBoothStats(@PathVariable Long id) {
        List<Booth> booths = boothMapper.selectByVenueId(id);
        BigDecimal totalArea = BigDecimal.ZERO;
        BigDecimal totalPrice = BigDecimal.ZERO;
        for (Booth b : booths) {
            if (b.getArea() != null) totalArea = totalArea.add(b.getArea());
            if (b.getBasePrice() != null) totalPrice = totalPrice.add(b.getBasePrice());
        }
        Map<String, Object> stats = new HashMap<>();
        stats.put("boothCount", booths.size());
        stats.put("totalArea", totalArea);
        stats.put("totalPrice", totalPrice);
        return ApiResult.success(stats);
    }

    /**
     * 新增场馆
     */
    @PostMapping
    @OperLog(module = "合作场馆", type = "CREATE", description = "新增场馆")
    public ApiResult<Void> save(@RequestBody Venue venue) {
        venueService.save(venue);
        return ApiResult.success(null);
    }

    /**
     * 更新场馆
     */
    @PutMapping
    @OperLog(module = "合作场馆", type = "UPDATE", description = "修改场馆")
    public ApiResult<Void> update(@RequestBody Venue venue) {
        venueService.updateById(venue);
        return ApiResult.success(null);
    }

    /**
     * 删除场馆
     */
    @DeleteMapping("/{id}")
    @OperLog(module = "合作场馆", type = "DELETE", description = "删除场馆")
    public ApiResult<Void> delete(@PathVariable Long id) {
        venueService.removeById(id);
        return ApiResult.success(null);
    }
}
