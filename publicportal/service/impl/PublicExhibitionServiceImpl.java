package com.enterprise.exhibition.publicportal.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.exhibition.common.exception.BusinessException;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.enterprise.entity.Enterprise;
import com.enterprise.exhibition.enterprise.mapper.EnterpriseMapper;
import com.enterprise.exhibition.exhibition.entity.Exhibition;
import com.enterprise.exhibition.exhibition.mapper.ExhibitionMapper;
import com.enterprise.exhibition.publicportal.service.PublicExhibitionService;
import com.enterprise.exhibition.publicportal.vo.PublicExhibitionDetailVO;
import com.enterprise.exhibition.publicportal.vo.PublicExhibitionListVO;
import com.enterprise.exhibition.publicportal.vo.PublicHomeStatsVO;
import com.enterprise.exhibition.publicportal.vo.PublicHomeVO;
import com.enterprise.exhibition.publicportal.vo.PublicTypeVO;
import com.enterprise.exhibition.venue.entity.ExhibitionType;
import com.enterprise.exhibition.venue.entity.Venue;
import com.enterprise.exhibition.venue.mapper.ExhibitionTypeMapper;
import com.enterprise.exhibition.venue.mapper.VenueMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 公开门户 - 展会浏览服务实现
 */
@Service
@RequiredArgsConstructor
public class PublicExhibitionServiceImpl implements PublicExhibitionService {

    private final ExhibitionMapper exhibitionMapper;
    private final VenueMapper venueMapper;
    private final ExhibitionTypeMapper exhibitionTypeMapper;
    private final EnterpriseMapper enterpriseMapper;

    /** 语义化状态常量 */
    private static final String STATUS_UPCOMING = "UPCOMING";
    private static final String STATUS_ONGOING = "ONGOING";
    private static final String STATUS_FINISHED = "FINISHED";

    @Override
    public PageResult<PublicExhibitionListVO> page(String status, Long typeId, String keyword,
                                                   long current, long size) {
        // 边界保护：防止外部传入 size=999999 拖垮数据库
        if (size <= 0 || size > 50) {
            size = 12;
        }
        if (current <= 0) {
            current = 1;
        }

        // 查询条件：只读「软删未命中」的展会（@TableLogic 自动加 WHERE deleted=0）
        LambdaQueryWrapper<Exhibition> wrapper = new LambdaQueryWrapper<>();
        if (typeId != null) {
            wrapper.eq(Exhibition::getTypeId, typeId);
        }
        if (StringUtils.hasText(keyword)) {
            String trimmed = keyword.trim();
            wrapper.and(w -> w.like(Exhibition::getName, trimmed)
                    .or().like(Exhibition::getLocation, trimmed));
        }

        // 状态分桶（基于实时时间窗口，不依赖 exhibition.status 字段）
        // 这样能避免管理端忘记把状态从 PREPARING 改成 IN_PROGRESS 时游客看不到展会
        LocalDateTime now = LocalDateTime.now();
        String normalizedStatus = status == null ? null : status.trim().toLowerCase();
        if ("upcoming".equals(normalizedStatus)) {
            wrapper.gt(Exhibition::getStartTime, now);
        } else if ("ongoing".equals(normalizedStatus)) {
            wrapper.le(Exhibition::getStartTime, now);
            wrapper.ge(Exhibition::getEndTime, now);
        } else if ("finished".equals(normalizedStatus)) {
            wrapper.lt(Exhibition::getEndTime, now);
        } else {
            // 默认（status 为空）：仅展示未结束的（即将开展 + 进行中）
            // 历史展会要靠 status=finished 显式查
            wrapper.ge(Exhibition::getEndTime, now);
        }

        // 排序：未结束的按开始时间升序（越早开展越靠前），已结束的按结束时间倒序（越近的越靠前）
        if ("finished".equals(normalizedStatus)) {
            wrapper.orderByDesc(Exhibition::getEndTime);
        } else {
            wrapper.orderByAsc(Exhibition::getStartTime);
        }

        Page<Exhibition> page = exhibitionMapper.selectPage(new Page<>(current, size), wrapper);
        List<Exhibition> records = page.getRecords();
        if (records == null || records.isEmpty()) {
            return PageResult.of(new ArrayList<>(), page.getTotal(), size, current);
        }

        // 批量查关联场馆 / 展会类型，避免 N+1
        List<PublicExhibitionListVO> vos = enrichListVO(records, now);
        return PageResult.of(vos, page.getTotal(), size, current);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PublicExhibitionDetailVO detail(Long id) {
        Exhibition exhibition = exhibitionMapper.selectById(id);
        if (exhibition == null) {
            // 不暴露"已软删"或"不存在"的细微差异，统一返回 404 语义
            throw new BusinessException("展会不存在或已下架");
        }

        // 浏览量 +1（不防刷，毕设场景接受同一访客多次刷新计数）
        // 单独 update 字段，避免把整行 update 一遍误触发 fill 注解
        Exhibition increment = new Exhibition();
        increment.setId(id);
        increment.setViewCount((exhibition.getViewCount() == null ? 0L : exhibition.getViewCount()) + 1);
        exhibitionMapper.updateById(increment);

        // 装配 VO
        PublicExhibitionDetailVO vo = new PublicExhibitionDetailVO();
        vo.setId(exhibition.getId());
        vo.setName(exhibition.getName());
        vo.setLocation(exhibition.getLocation());
        vo.setBannerImage(exhibition.getBannerImage());
        vo.setStartTime(exhibition.getStartTime());
        vo.setEndTime(exhibition.getEndTime());
        vo.setPublicStatus(computePublicStatus(exhibition.getStartTime(), exhibition.getEndTime(), LocalDateTime.now()));
        // 公网简介取值优先级：description（专用字段） → remark（兼容老数据）
        // 老库迁移前 description 为空，此时回退到 remark；迁移脚本执行后两者解耦
        String desc = exhibition.getDescription();
        if (desc == null || desc.isEmpty()) {
            desc = exhibition.getRemark();
        }
        vo.setDescription(desc);
        vo.setHighlights(splitHighlights(exhibition.getHighlights()));
        vo.setViewCount(increment.getViewCount());
        vo.setActualAttendance(exhibition.getActualAttendance() == null ? 0 : exhibition.getActualAttendance());

        // 关联场馆 / 类型
        Venue detailVenue = exhibition.getVenueId() == null ? null
                : venueMapper.selectById(exhibition.getVenueId());
        if (detailVenue != null) {
            vo.setVenueName(detailVenue.getName());
            vo.setCountry(detailVenue.getCountry());
        }
        // city 走专用解析逻辑：先按展会名关键词反推，避免 venue 共用导致的脏数据
        vo.setCity(resolveCity(exhibition, detailVenue));
        if (exhibition.getTypeId() != null) {
            ExhibitionType type = exhibitionTypeMapper.selectById(exhibition.getTypeId());
            if (type != null) {
                vo.setTypeName(type.getName());
                vo.setTypeColor(type.getColor());
            }
        }
        return vo;
    }

    // ============================================================
    // 私有辅助方法
    // ============================================================

    /**
     * 把展会列表批量装配成 VO
     * 用 selectBatchIds 一次性拉关联场馆 / 类型，避免 N+1 查询
     */
    private List<PublicExhibitionListVO> enrichListVO(List<Exhibition> records, LocalDateTime now) {
        // 收集去重后的关联 ID
        List<Long> venueIds = records.stream()
                .map(Exhibition::getVenueId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        List<Long> typeIds = records.stream()
                .map(Exhibition::getTypeId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Map<Long, Venue> venueMap = venueIds.isEmpty()
                ? java.util.Collections.emptyMap()
                : venueMapper.selectBatchIds(venueIds).stream()
                .collect(Collectors.toMap(Venue::getId, v -> v));
        Map<Long, ExhibitionType> typeMap = typeIds.isEmpty()
                ? java.util.Collections.emptyMap()
                : exhibitionTypeMapper.selectBatchIds(typeIds).stream()
                .collect(Collectors.toMap(ExhibitionType::getId, t -> t));

        return records.stream().map(e -> {
            PublicExhibitionListVO vo = new PublicExhibitionListVO();
            vo.setId(e.getId());
            vo.setName(e.getName());
            vo.setLocation(e.getLocation());
            vo.setBannerImage(e.getBannerImage());
            vo.setStartTime(e.getStartTime());
            vo.setEndTime(e.getEndTime());
            vo.setPublicStatus(computePublicStatus(e.getStartTime(), e.getEndTime(), now));
            vo.setViewCount(e.getViewCount() == null ? 0L : e.getViewCount());
            vo.setActualAttendance(e.getActualAttendance() == null ? 0 : e.getActualAttendance());

            Venue venue = e.getVenueId() == null ? null : venueMap.get(e.getVenueId());
            // 用专用解析器，避免 venue 共用导致城市错位
            vo.setCity(resolveCity(e, venue));
            ExhibitionType type = e.getTypeId() == null ? null : typeMap.get(e.getTypeId());
            if (type != null) {
                vo.setTypeName(type.getName());
                vo.setTypeColor(type.getColor());
            }
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * 按时间窗口算公开门户的语义化状态
     * 不依赖 exhibition.status 字段，避免管理员忘记切状态导致前台展示不出
     */
    private String computePublicStatus(LocalDateTime start, LocalDateTime end, LocalDateTime now) {
        if (start == null || end == null) {
            // 兜底：缺时间的展会一律视作即将开展（不该有这种数据，但防御一下）
            return STATUS_UPCOMING;
        }
        if (now.isBefore(start)) {
            return STATUS_UPCOMING;
        }
        if (now.isAfter(end)) {
            return STATUS_FINISHED;
        }
        return STATUS_ONGOING;
    }

    /**
     * 城市关键词映射表（按出现顺序匹配，先到先得）
     *
     * 之所以独立一份"按 exhibition.name 解析城市"的逻辑，而不是直接取 venue.city，
     * 是因为 demo 数据库里多个展会共用同一条 venue 记录，venue.city 一旦被某场展会覆盖，
     * 其它共享 venue 的展会城市就跟着错位（典型脏数据）。
     *
     * 解析顺序：
     *  1. 先按本表的关键词反推（"日本东京机械展览会" → "东京"）
     *  2. 没匹配到再尝试从 location 抽前两个字 + "市/省"
     *  3. 最终兜底用 venue.city
     *
     * 如果将来要增加城市关键词，只需在数组里追加二元组即可，前端无感知。
     */
    private static final String[][] CITY_KEYWORDS = {
            // 国外
            {"汉诺威", "汉诺威"},
            {"CES", "拉斯维加斯"},
            {"拉斯维加斯", "拉斯维加斯"},
            {"莫斯科", "莫斯科"},
            {"迪拜", "迪拜"},
            {"法兰克福", "法兰克福"},
            {"慕尼黑", "慕尼黑"},
            {"柏林", "柏林"},
            {"伦敦", "伦敦"},
            {"巴黎", "巴黎"},
            {"东京", "东京"},
            {"大阪", "大阪"},
            {"首尔", "首尔"},
            {"曼谷", "曼谷"},
            {"泰国", "曼谷"},
            {"胡志明", "胡志明"},
            {"越南", "胡志明"},
            // 国内
            {"北京", "北京"},
            {"上海", "上海"},
            {"广州", "广州"},
            {"深圳", "深圳"},
            {"杭州", "杭州"},
            {"成都", "成都"},
            {"武汉", "武汉"},
            {"西安", "西安"},
            {"重庆", "重庆"},
            {"南京", "南京"},
            {"苏州", "苏州"}
    };

    /**
     * 解析展会城市（绕开 venue 共用导致的脏数据）
     *
     * @param exhibition 展会实体（取 name / location）
     * @param venue      关联场馆（兜底用，可能为 null）
     */
    private String resolveCity(Exhibition exhibition, Venue venue) {
        if (exhibition == null) {
            return venue == null ? null : venue.getCity();
        }
        // 1. 优先按展会名匹配关键词
        String name = exhibition.getName();
        if (StringUtils.hasText(name)) {
            for (String[] kv : CITY_KEYWORDS) {
                if (name.contains(kv[0])) {
                    return kv[1];
                }
            }
        }
        // 2. 退化：从 location 抽 "XX市" 或 "XX省" 前缀
        String location = exhibition.getLocation();
        if (StringUtils.hasText(location)) {
            // 匹配前 2-3 个汉字 + "市"/"省"
            int idx = location.indexOf("市");
            if (idx > 0 && idx <= 3) {
                return location.substring(0, idx);
            }
        }
        // 3. 最终兜底：用 venue.city（脏数据情况下也别空着）
        return venue == null ? null : venue.getCity();
    }

    /**
     * 把运营手填的 highlights 文本按换行 / 分号 切成数组
     * 兼容 \n / \r\n / 中文分号，让运营怎么写都行
     */
    private List<String> splitHighlights(String raw) {
        if (!StringUtils.hasText(raw)) {
            return new ArrayList<>();
        }
        return Arrays.stream(raw.split("[\\r\\n;；]+"))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
    }

    // ============================================================
    // 营销首页聚合
    // ============================================================

    /** 各分区的展会条数限制（避免一次返回太多） */
    private static final int FEATURED_LIMIT = 3;
    private static final int UPCOMING_LIMIT = 6;
    private static final int ONGOING_LIMIT = 4;
    private static final int FINISHED_LIMIT = 8;

    @Override
    public PublicHomeVO home() {
        LocalDateTime now = LocalDateTime.now();

        // 一次性查关联表，后面装配 VO 共用
        // 这里取所有 venue / type，避免每个分区单独查带来的多次小查询
        Map<Long, Venue> venueMap = venueMapper.selectList(null).stream()
                .collect(Collectors.toMap(Venue::getId, v -> v, (a, b) -> a));
        List<ExhibitionType> allTypes = exhibitionTypeMapper.selectList(null);
        Map<Long, ExhibitionType> typeMap = allTypes.stream()
                .collect(Collectors.toMap(ExhibitionType::getId, t -> t, (a, b) -> a));

        PublicHomeVO vo = new PublicHomeVO();
        vo.setFeatured(queryFeatured(now, venueMap, typeMap));
        vo.setUpcoming(queryUpcoming(now, venueMap, typeMap));
        vo.setOngoing(queryOngoing(now, venueMap, typeMap));
        vo.setFinished(queryFinished(now, venueMap, typeMap));
        vo.setStats(queryStats());
        vo.setTypes(buildTypeList(allTypes));
        return vo;
    }

    /**
     * 精选热门展会（未结束 + view_count 倒序前 N 场）
     * 用作首页 Hero 轮播；如果数据库里热门展会不足 N 条，会用即将开展的填补
     */
    private List<PublicExhibitionListVO> queryFeatured(LocalDateTime now,
                                                       Map<Long, Venue> venueMap,
                                                       Map<Long, ExhibitionType> typeMap) {
        LambdaQueryWrapper<Exhibition> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(Exhibition::getEndTime, now); // 仅未结束
        wrapper.orderByDesc(Exhibition::getViewCount)
                .orderByAsc(Exhibition::getStartTime);
        wrapper.last("LIMIT " + FEATURED_LIMIT);
        return enrichListVOWithMaps(exhibitionMapper.selectList(wrapper), now, venueMap, typeMap);
    }

    /** 即将开展（startTime > now，按 startTime 升序） */
    private List<PublicExhibitionListVO> queryUpcoming(LocalDateTime now,
                                                       Map<Long, Venue> venueMap,
                                                       Map<Long, ExhibitionType> typeMap) {
        LambdaQueryWrapper<Exhibition> wrapper = new LambdaQueryWrapper<>();
        wrapper.gt(Exhibition::getStartTime, now);
        wrapper.orderByAsc(Exhibition::getStartTime);
        wrapper.last("LIMIT " + UPCOMING_LIMIT);
        return enrichListVOWithMaps(exhibitionMapper.selectList(wrapper), now, venueMap, typeMap);
    }

    /** 正在进行（startTime ≤ now ≤ endTime） */
    private List<PublicExhibitionListVO> queryOngoing(LocalDateTime now,
                                                      Map<Long, Venue> venueMap,
                                                      Map<Long, ExhibitionType> typeMap) {
        LambdaQueryWrapper<Exhibition> wrapper = new LambdaQueryWrapper<>();
        wrapper.le(Exhibition::getStartTime, now);
        wrapper.ge(Exhibition::getEndTime, now);
        wrapper.orderByAsc(Exhibition::getStartTime);
        wrapper.last("LIMIT " + ONGOING_LIMIT);
        return enrichListVOWithMaps(exhibitionMapper.selectList(wrapper), now, venueMap, typeMap);
    }

    /**
     * 历史回顾（endTime &lt; now，按 actual_attendance 倒序）
     * 拿到场人次最多的几场展会，作为对外的招商背书
     */
    private List<PublicExhibitionListVO> queryFinished(LocalDateTime now,
                                                       Map<Long, Venue> venueMap,
                                                       Map<Long, ExhibitionType> typeMap) {
        LambdaQueryWrapper<Exhibition> wrapper = new LambdaQueryWrapper<>();
        wrapper.lt(Exhibition::getEndTime, now);
        wrapper.orderByDesc(Exhibition::getActualAttendance)
                .orderByDesc(Exhibition::getEndTime);
        wrapper.last("LIMIT " + FINISHED_LIMIT);
        return enrichListVOWithMaps(exhibitionMapper.selectList(wrapper), now, venueMap, typeMap);
    }

    /** 用预先加载的 venue/type Map 装配 VO，避免每个分区单独查 */
    private List<PublicExhibitionListVO> enrichListVOWithMaps(List<Exhibition> records,
                                                              LocalDateTime now,
                                                              Map<Long, Venue> venueMap,
                                                              Map<Long, ExhibitionType> typeMap) {
        if (records == null || records.isEmpty()) {
            return new ArrayList<>();
        }
        return records.stream().map(e -> {
            PublicExhibitionListVO v = new PublicExhibitionListVO();
            v.setId(e.getId());
            v.setName(e.getName());
            v.setLocation(e.getLocation());
            v.setBannerImage(e.getBannerImage());
            v.setStartTime(e.getStartTime());
            v.setEndTime(e.getEndTime());
            v.setPublicStatus(computePublicStatus(e.getStartTime(), e.getEndTime(), now));
            v.setViewCount(e.getViewCount() == null ? 0L : e.getViewCount());
            v.setActualAttendance(e.getActualAttendance() == null ? 0 : e.getActualAttendance());
            Venue venue = e.getVenueId() == null ? null : venueMap.get(e.getVenueId());
            // 用专用解析器，避免 venue 共用导致城市错位
            v.setCity(resolveCity(e, venue));
            ExhibitionType type = e.getTypeId() == null ? null : typeMap.get(e.getTypeId());
            if (type != null) {
                v.setTypeName(type.getName());
                v.setTypeColor(type.getColor());
            }
            return v;
        }).collect(Collectors.toList());
    }

    /**
     * 全站统计数据（用于"数据墙"滚动数字）
     *
     * 用 SQL count / sum 而不是把表全拉到内存遍历，避免数据规模上来后内存爆炸
     */
    private PublicHomeStatsVO queryStats() {
        PublicHomeStatsVO stats = new PublicHomeStatsVO();

        // 累计展会数（@TableLogic 自动加 deleted=0）
        stats.setTotalExhibitions(exhibitionMapper.selectCount(null));

        // 累计参展企业数
        stats.setTotalEnterprises(enterpriseMapper.selectCount(null));

        // 累计到场人次：SUM(actual_attendance)
        // 用 QueryWrapper 写原生聚合，避免把所有展会拉到内存再 stream sum
        QueryWrapper<Exhibition> sumWrapper = new QueryWrapper<>();
        sumWrapper.select("IFNULL(SUM(actual_attendance), 0) AS total_attendance");
        Map<String, Object> sumResult = exhibitionMapper.selectMaps(sumWrapper)
                .stream().findFirst().orElse(null);
        long totalAttendance = 0L;
        if (sumResult != null && sumResult.get("total_attendance") != null) {
            totalAttendance = ((Number) sumResult.get("total_attendance")).longValue();
        }
        stats.setTotalAttendance(totalAttendance);

        // 覆盖城市数：venue 表去重 city 计数
        QueryWrapper<Venue> cityWrapper = new QueryWrapper<>();
        cityWrapper.select("COUNT(DISTINCT city) AS city_count").isNotNull("city").ne("city", "");
        Map<String, Object> cityResult = venueMapper.selectMaps(cityWrapper)
                .stream().findFirst().orElse(null);
        long cityCount = 0L;
        if (cityResult != null && cityResult.get("city_count") != null) {
            cityCount = ((Number) cityResult.get("city_count")).longValue();
        }
        stats.setTotalCities(cityCount);

        return stats;
    }

    /** 把 ExhibitionType 实体转成精简的 PublicTypeVO，并按 sortOrder 升序 */
    private List<PublicTypeVO> buildTypeList(List<ExhibitionType> types) {
        if (types == null || types.isEmpty()) {
            return new ArrayList<>();
        }
        return types.stream()
                .sorted((a, b) -> {
                    Integer sa = a.getSortOrder() == null ? Integer.MAX_VALUE : a.getSortOrder();
                    Integer sb = b.getSortOrder() == null ? Integer.MAX_VALUE : b.getSortOrder();
                    return sa.compareTo(sb);
                })
                .map(t -> {
                    PublicTypeVO v = new PublicTypeVO();
                    v.setId(t.getId());
                    v.setName(t.getName());
                    v.setColor(t.getColor());
                    v.setIcon(t.getIcon());
                    return v;
                })
                .collect(Collectors.toList());
    }
}
