package com.enterprise.exhibition.venue.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.enterprise.exhibition.venue.entity.Venue;

import java.util.List;

/**
 * 场馆服务接口
 */
public interface VenueService extends IService<Venue> {

    /**
     * 获取所有场馆列表
     * @return 场馆列表
     */
    List<Venue> listAll();

    /**
     * 根据类型获取场馆列表
     * @param type 场馆类型：DOMESTIC/OVERSEAS
     * @return 场馆列表
     */
    List<Venue> listByType(String type);

    /**
     * 根据ID获取场馆详情
     * @param id 场馆ID
     * @return 场馆信息
     */
    Venue getDetail(Long id);
}
