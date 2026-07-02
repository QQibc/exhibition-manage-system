package com.enterprise.exhibition.venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.exhibition.venue.entity.ExhibitionBooth;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 展会展位状态数据访问层
 */
@Mapper
public interface ExhibitionBoothMapper extends BaseMapper<ExhibitionBooth> {

    /**
     * 根据展会ID查询所有展位状态
     * @param exhibitionId 展会ID
     * @return 展位状态列表
     */
    @Select("SELECT * FROM exhibition_booth WHERE exhibition_id = #{exhibitionId}")
    List<ExhibitionBooth> selectByExhibitionId(@Param("exhibitionId") Long exhibitionId);

    /**
     * 根据企业用户ID查询其预约的展位
     * @param enterpriseId 企业用户ID
     * @return 预约的展位列表
     */
    @Select("SELECT * FROM exhibition_booth WHERE enterprise_id = #{enterpriseId} ORDER BY reserved_time DESC")
    List<ExhibitionBooth> selectByEnterpriseId(@Param("enterpriseId") Long enterpriseId);

    /**
     * 统计展会的可用展位数
     * @param exhibitionId 展会ID
     * @return 可用展位数
     */
    @Select("SELECT COUNT(*) FROM exhibition_booth WHERE exhibition_id = #{exhibitionId} AND status IN ('AVAILABLE', 'REJECTED', 'CANCELLED')")
    int countAvailableByExhibitionId(@Param("exhibitionId") Long exhibitionId);
}
