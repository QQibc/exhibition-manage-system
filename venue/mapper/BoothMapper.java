package com.enterprise.exhibition.venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.exhibition.venue.entity.Booth;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 展位数据访问层
 */
@Mapper
public interface BoothMapper extends BaseMapper<Booth> {

    /**
     * 根据场馆ID查询所有展位
     * @param venueId 场馆ID
     * @return 展位列表
     */
    @Select("SELECT * FROM booth WHERE venue_id = #{venueId} AND deleted = 0 ORDER BY row_num, col_num")
    List<Booth> selectByVenueId(@Param("venueId") Long venueId);
}
