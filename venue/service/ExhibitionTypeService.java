package com.enterprise.exhibition.venue.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.enterprise.exhibition.venue.entity.ExhibitionType;

import java.util.List;

/**
 * 展会类型服务接口
 */
public interface ExhibitionTypeService extends IService<ExhibitionType> {

    /**
     * 获取所有展会类型列表
     * @return 展会类型列表
     */
    List<ExhibitionType> listAll();

    /**
     * 根据编码获取展会类型
     * @param code 类型编码
     * @return 展会类型
     */
    ExhibitionType getByCode(String code);
}
