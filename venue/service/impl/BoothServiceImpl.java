package com.enterprise.exhibition.venue.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.enterprise.exhibition.exhibition.entity.Exhibition;
import com.enterprise.exhibition.exhibition.mapper.ExhibitionMapper;
import com.enterprise.exhibition.venue.entity.Booth;
import com.enterprise.exhibition.venue.entity.ExhibitionBooth;
import com.enterprise.exhibition.venue.mapper.BoothMapper;
import com.enterprise.exhibition.venue.mapper.ExhibitionBoothMapper;
import com.enterprise.exhibition.venue.service.BoothService;
import com.enterprise.exhibition.venue.vo.BoothVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 展位服务实现类
 */
@Service
public class BoothServiceImpl extends ServiceImpl<BoothMapper, Booth> implements BoothService {

    @Autowired
    private BoothMapper boothMapper;

    @Autowired
    private ExhibitionMapper exhibitionMapper;

    @Autowired
    private ExhibitionBoothMapper exhibitionBoothMapper;

    /**
     * 根据场馆ID获取展位列表
     * @param venueId 场馆ID
     * @return 展位列表
     */
    @Override
    public List<Booth> listByVenueId(Long venueId) {
        return boothMapper.selectByVenueId(venueId);
    }

    /**
     * 根据展会ID获取展位列表（包含状态信息）
     * @param exhibitionId 展会ID
     * @return 展位VO列表（包含预约状态）
     */
    @Override
    public List<BoothVO> listByExhibitionId(Long exhibitionId) {
        // 获取展会信息
        Exhibition exhibition = exhibitionMapper.selectById(exhibitionId);
        if (exhibition == null || exhibition.getVenueId() == null) {
            return new ArrayList<>();
        }

        // 获取场馆的所有展位
        List<Booth> booths = boothMapper.selectByVenueId(exhibition.getVenueId());

        // 获取该展会的展位状态
        List<ExhibitionBooth> exhibitionBooths = exhibitionBoothMapper.selectByExhibitionId(exhibitionId);
        Map<Long, ExhibitionBooth> statusMap = exhibitionBooths.stream()
                .collect(Collectors.toMap(ExhibitionBooth::getBoothId, eb -> eb));

        // 组装VO
        List<BoothVO> result = new ArrayList<>();
        for (Booth booth : booths) {
            BoothVO vo = new BoothVO();
            BeanUtils.copyProperties(booth, vo);
            vo.setNearEntrance(booth.getNearEntrance() != null && booth.getNearEntrance() == 1);
            vo.setNearElevator(booth.getNearElevator() != null && booth.getNearElevator() == 1);
            vo.setNearRestroom(booth.getNearRestroom() != null && booth.getNearRestroom() == 1);

            // 设置展会展位状态
            ExhibitionBooth eb = statusMap.get(booth.getId());
            if (eb != null) {
                vo.setExhibitionBoothId(eb.getId());
                // REJECTED / CANCELLED 的展位在地图上显示为可预约
                String displayStatus = ("REJECTED".equals(eb.getStatus()) || "CANCELLED".equals(eb.getStatus()))
                        ? "AVAILABLE" : eb.getStatus();
                vo.setStatus(displayStatus);
                vo.setPrice(eb.getPrice() != null ? eb.getPrice() : booth.getBasePrice());
                vo.setEnterpriseName(("REJECTED".equals(eb.getStatus()) || "CANCELLED".equals(eb.getStatus()))
                        ? null : eb.getEnterpriseName());
            } else {
                // 没有状态记录，默认可预约
                vo.setStatus("AVAILABLE");
                vo.setPrice(booth.getBasePrice());
            }

            result.add(vo);
        }

        return result;
    }
}
