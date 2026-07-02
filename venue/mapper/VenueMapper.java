package com.enterprise.exhibition.venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.exhibition.venue.entity.Venue;
import org.apache.ibatis.annotations.Mapper;

/**
 * 场馆数据访问层
 */
@Mapper
public interface VenueMapper extends BaseMapper<Venue> {
}
