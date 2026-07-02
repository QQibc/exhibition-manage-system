package com.enterprise.exhibition.venue.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.enterprise.exhibition.venue.entity.Venue;
import com.enterprise.exhibition.venue.mapper.VenueMapper;
import com.enterprise.exhibition.venue.service.VenueService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 场馆服务实现类
 */
@Service
public class VenueServiceImpl extends ServiceImpl<VenueMapper, Venue> implements VenueService {

    /**
     * 获取所有场馆列表
     * @return 场馆列表
     */
    @Override
    public List<Venue> listAll() {
        return list(new LambdaQueryWrapper<Venue>()
                .orderByAsc(Venue::getType)
                .orderByAsc(Venue::getId));
    }

    /**
     * 根据类型获取场馆列表
     * @param type 场馆类型：DOMESTIC/OVERSEAS
     * @return 场馆列表
     */
    @Override
    public List<Venue> listByType(String type) {
        return list(new LambdaQueryWrapper<Venue>()
                .eq(Venue::getType, type)
                .orderByAsc(Venue::getId));
    }

    /**
     * 根据ID获取场馆详情
     * @param id 场馆ID
     * @return 场馆信息
     */
    @Override
    public Venue getDetail(Long id) {
        return getById(id);
    }
}
