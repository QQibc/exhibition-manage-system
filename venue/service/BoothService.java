package com.enterprise.exhibition.venue.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.enterprise.exhibition.venue.entity.Booth;
import com.enterprise.exhibition.venue.vo.BoothVO;

import java.util.List;

/**
 * 展位服务接口
 */
public interface BoothService extends IService<Booth> {

    /**
     * 根据场馆ID获取展位列表
     * @param venueId 场馆ID
     * @return 展位列表
     */
    List<Booth> listByVenueId(Long venueId);

    /**
     * 根据展会ID获取展位列表（包含状态信息）
     * @param exhibitionId 展会ID
     * @return 展位VO列表（包含预约状态）
     */
    List<BoothVO> listByExhibitionId(Long exhibitionId);
}
