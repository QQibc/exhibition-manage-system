package com.enterprise.exhibition.venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.exhibition.venue.entity.ExhibitionType;
import org.apache.ibatis.annotations.Mapper;

/**
 * 展会类型数据访问层
 */
@Mapper
public interface ExhibitionTypeMapper extends BaseMapper<ExhibitionType> {
}
