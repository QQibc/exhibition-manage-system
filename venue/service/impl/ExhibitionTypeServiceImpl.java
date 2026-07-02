package com.enterprise.exhibition.venue.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.enterprise.exhibition.venue.entity.ExhibitionType;
import com.enterprise.exhibition.venue.mapper.ExhibitionTypeMapper;
import com.enterprise.exhibition.venue.service.ExhibitionTypeService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 展会类型服务实现类
 */
@Service
public class ExhibitionTypeServiceImpl extends ServiceImpl<ExhibitionTypeMapper, ExhibitionType> implements ExhibitionTypeService {

    /**
     * 获取所有展会类型列表
     * @return 展会类型列表
     */
    @Override
    public List<ExhibitionType> listAll() {
        return list(new LambdaQueryWrapper<ExhibitionType>()
                .orderByAsc(ExhibitionType::getSortOrder));
    }

    /**
     * 根据编码获取展会类型
     * @param code 类型编码
     * @return 展会类型
     */
    @Override
    public ExhibitionType getByCode(String code) {
        return getOne(new LambdaQueryWrapper<ExhibitionType>()
                .eq(ExhibitionType::getCode, code));
    }
}
