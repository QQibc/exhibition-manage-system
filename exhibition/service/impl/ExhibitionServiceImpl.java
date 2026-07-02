package com.enterprise.exhibition.exhibition.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.exhibition.common.enums.ExhibitionStatusEnum;
import com.enterprise.exhibition.common.exception.BusinessException;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.exhibition.dto.ExhibitionPageQueryDTO;
import com.enterprise.exhibition.exhibition.dto.ExhibitionSaveDTO;
import com.enterprise.exhibition.exhibition.dto.ExhibitionStatusDTO;
import com.enterprise.exhibition.exhibition.dto.ExhibitionUpdateDTO;
import com.enterprise.exhibition.exhibition.entity.Exhibition;
import com.enterprise.exhibition.exhibition.mapper.ExhibitionMapper;
import com.enterprise.exhibition.exhibition.excel.ExhibitionExcelData;
import com.enterprise.exhibition.exhibition.service.ExhibitionService;
import com.enterprise.exhibition.exhibition.vo.ExhibitionVO;
import com.enterprise.exhibition.participation.service.ParticipationService;
import com.enterprise.exhibition.participation.dto.ParticipationPageQueryDTO;
import com.enterprise.exhibition.participation.vo.ParticipationVO;
import com.enterprise.exhibition.payment.service.PaymentService;
import com.enterprise.exhibition.payment.vo.PaymentVO;
import com.enterprise.exhibition.system.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExhibitionServiceImpl implements ExhibitionService {

    private final ExhibitionMapper exhibitionMapper;
    private final ParticipationService participationService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;
    private final com.enterprise.exhibition.venue.service.VenueService venueService;
    private final com.enterprise.exhibition.venue.service.ExhibitionTypeService exhibitionTypeService;
    private final com.enterprise.exhibition.venue.service.ExhibitionBoothService exhibitionBoothService;

    @Override
    public PageResult<ExhibitionVO> page(ExhibitionPageQueryDTO queryDTO) {
        long current = queryDTO.getCurrent() == null ? 1L : queryDTO.getCurrent();
        long size = queryDTO.getSize() == null ? 10L : queryDTO.getSize();

        Page<Exhibition> page = new Page<>(current, size);
        LambdaQueryWrapper<Exhibition> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.like(StringUtils.hasText(queryDTO.getKeyword()), Exhibition::getName, queryDTO.getKeyword())
                .eq(StringUtils.hasText(queryDTO.getType()), Exhibition::getType, queryDTO.getType());

        // 处理状态过滤
        if (StringUtils.hasText(queryDTO.getStatus())) {
            String status = queryDTO.getStatus();
            if (status.contains(",")) {
                // 如果包含逗号，说明是多状态查询
                queryWrapper.in(Exhibition::getStatus, (Object[]) status.split(","));
            } else {
                queryWrapper.eq(Exhibition::getStatus, status);
            }
        }

        queryWrapper.orderByDesc(Exhibition::getCreatedTime);

        Page<Exhibition> resultPage = exhibitionMapper.selectPage(page, queryWrapper);
        List<ExhibitionVO> records = resultPage.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, resultPage.getTotal(), resultPage.getCurrent(), resultPage.getSize());
    }

    @Override
    public ExhibitionVO detail(Long id) {
        // 详情查询前惰性关闭过期报名，保证业务状态与时间处理器一致
        autoCloseExpiredRegistrations();
        Exhibition exhibition = exhibitionMapper.selectById(id);
        if (exhibition == null) {
            throw new BusinessException("展会信息不存在");
        }
        return toVO(exhibition);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(ExhibitionSaveDTO saveDTO) {
        validateStatus(saveDTO.getStatus());

        Exhibition exhibition = new Exhibition();
        BeanUtils.copyProperties(saveDTO, exhibition);
        exhibition.setStatus("PREPARING");
        // 根据场馆所在国家自动对齐展会类型，防止表单提交与实际场馆不一致
        alignExhibitionTypeWithVenue(exhibition);
        // 报名截止日期 = 开展前3天自动算
        if (exhibition.getStartTime() != null) {
            exhibition.setRegistrationDeadline(exhibition.getStartTime().toLocalDate().minusDays(3));
        } else if (StringUtils.hasText(saveDTO.getRegistrationDeadline())) {
            exhibition.setRegistrationDeadline(java.time.LocalDate.parse(saveDTO.getRegistrationDeadline()));
        }
        // 默认报名状态为开放报名
        if (!StringUtils.hasText(exhibition.getRegistrationStatus())) {
            exhibition.setRegistrationStatus("OPEN");
        }
        exhibitionMapper.insert(exhibition);

        // 关联场馆时自动初始化展位数据
        if (exhibition.getVenueId() != null) {
            exhibitionBoothService.initExhibitionBooths(exhibition.getId(), exhibition.getVenueId());
        }
        
        // 发送通知：新展会发布
        notificationService.createBizNotification(
            "NOTICE",
            "新展会发布",
            String.format("新展会【%s】已发布，欢迎各部门开始招展筹备。", exhibition.getName()),
            "EXHIBITION",
            exhibition.getId()
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ExhibitionUpdateDTO updateDTO) {
        Exhibition exhibition = exhibitionMapper.selectById(updateDTO.getId());
        if (exhibition == null) {
            throw new BusinessException("展会信息不存在");
        }

        validateStatus(updateDTO.getStatus());

        // 记录旧场馆ID，用于判断是否需要重新初始化展位
        Long oldVenueId = exhibition.getVenueId();

        exhibition.setName(updateDTO.getName());
        exhibition.setLocation(updateDTO.getLocation());
        exhibition.setType(updateDTO.getType());
        exhibition.setTargetArea(updateDTO.getTargetArea());
        exhibition.setTargetAmount(updateDTO.getTargetAmount());
        exhibition.setStartTime(updateDTO.getStartTime());
        exhibition.setEndTime(updateDTO.getEndTime());
        exhibition.setStatus(updateDTO.getStatus());
        exhibition.setRemark(updateDTO.getRemark());
        // 三个公网/运营字段：与 save() 通过 BeanUtils 拷贝口径对齐
        // 不写到 update 里就会出现"新增能填、编辑保存后丢"的诡异 bug
        exhibition.setDescription(updateDTO.getDescription());
        exhibition.setHighlights(updateDTO.getHighlights());
        exhibition.setActualAttendance(updateDTO.getActualAttendance());
        exhibition.setVenueId(updateDTO.getVenueId());
        exhibition.setTypeId(updateDTO.getTypeId());
        exhibition.setBannerImage(updateDTO.getBannerImage());
        exhibition.setRegistrationStatus(updateDTO.getRegistrationStatus());
        // 根据场馆所在国家自动对齐展会类型，防止表单提交与实际场馆不一致
        alignExhibitionTypeWithVenue(exhibition);
        // 报名截止日期 = 开展前3天自动算
        if (exhibition.getStartTime() != null) {
            exhibition.setRegistrationDeadline(exhibition.getStartTime().toLocalDate().minusDays(3));
        } else if (StringUtils.hasText(updateDTO.getRegistrationDeadline())) {
            exhibition.setRegistrationDeadline(java.time.LocalDate.parse(updateDTO.getRegistrationDeadline()));
        } else {
            exhibition.setRegistrationDeadline(null);
        }
        exhibitionMapper.updateById(exhibition);

        // 场馆变更时重新初始化展位（仅当场馆从无到有，或从一个换到另一个）
        Long newVenueId = updateDTO.getVenueId();
        if (newVenueId != null && !newVenueId.equals(oldVenueId)) {
            // 前置校验：若已有非 AVAILABLE 的展位（已预约/已售出/已拒绝/已取消），
            // 换场馆会导致 booth_id 指向旧场馆、展位数失真、企业前台出现幽灵展位等脏数据。
            // 这里强制要求管理员先处理（拒绝或取消）已有预约，再换场馆。
            long nonAvailableCount = exhibitionBoothService.count(
                new LambdaQueryWrapper<com.enterprise.exhibition.venue.entity.ExhibitionBooth>()
                    .eq(com.enterprise.exhibition.venue.entity.ExhibitionBooth::getExhibitionId, exhibition.getId())
                    .ne(com.enterprise.exhibition.venue.entity.ExhibitionBooth::getStatus, "AVAILABLE")
            );
            if (nonAvailableCount > 0) {
                throw new BusinessException(
                    "该展会已有 " + nonAvailableCount + " 条企业预约/售出记录，无法更换场馆。请先处理已有预约后再操作。"
                );
            }
            // 此时确定全部都是 AVAILABLE，可以安全全删再按新场馆初始化
            exhibitionBoothService.remove(
                new LambdaQueryWrapper<com.enterprise.exhibition.venue.entity.ExhibitionBooth>()
                    .eq(com.enterprise.exhibition.venue.entity.ExhibitionBooth::getExhibitionId, exhibition.getId())
            );
            exhibitionBoothService.initExhibitionBooths(exhibition.getId(), newVenueId);
        }
    }

    /**
     * 删除展会
     * <p>
     * 业务约束（防止产生孤儿预约记录，导致前端 exhibitionName 反查为 null）：
     * <ul>
     *   <li>含未结案（RESERVED / SOLD）预约时 <b>禁止删除</b>，提示先取消或结案</li>
     *   <li>仅当所有关联预约都是 CANCELLED / REJECTED 等终态时，才允许删除展会及其关联预约</li>
     * </ul>
     * 这条约束跟 "换场馆守卫" 同源——都是为了避免外键悬空。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (exhibitionMapper.selectById(id) == null) {
            throw new BusinessException("展会信息不存在");
        }

        // 校验是否有未结案的预约
        long activeCount = exhibitionBoothService.count(
            new LambdaQueryWrapper<com.enterprise.exhibition.venue.entity.ExhibitionBooth>()
                .eq(com.enterprise.exhibition.venue.entity.ExhibitionBooth::getExhibitionId, id)
                .in(com.enterprise.exhibition.venue.entity.ExhibitionBooth::getStatus, "RESERVED", "SOLD")
        );
        if (activeCount > 0) {
            throw new BusinessException(
                String.format("该展会已有 %d 条未结案的企业预约（待审核/已确认），无法删除。请先在【预约管理】处理后再删除。",
                    activeCount)
            );
        }

        // 终态预约（CANCELLED/REJECTED/AVAILABLE）允许随展会一起清掉，避免孤儿记录污染前端展示
        exhibitionBoothService.remove(
            new LambdaQueryWrapper<com.enterprise.exhibition.venue.entity.ExhibitionBooth>()
                .eq(com.enterprise.exhibition.venue.entity.ExhibitionBooth::getExhibitionId, id)
        );
        exhibitionMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, ExhibitionStatusDTO statusDTO) {
        Exhibition exhibition = exhibitionMapper.selectById(id);
        if (exhibition == null) {
            throw new BusinessException("展会信息不存在");
        }

        validateStatus(statusDTO.getStatus());

        String oldStatus = exhibition.getStatus();
        exhibition.setStatus(statusDTO.getStatus());
        exhibitionMapper.updateById(exhibition);
        
        // 如果展会状态变为“已结束”，发送归档通知
        if ("FINISHED".equals(statusDTO.getStatus()) && !"FINISHED".equals(oldStatus)) {
            notificationService.createBizNotification(
                "NOTICE",
                "展会已归档提醒",
                String.format("展会【%s】已被标记为已结束，相关统计数据已归档。", exhibition.getName()),
                "EXHIBITION",
                exhibition.getId()
            );
        }
    }

    private ExhibitionVO toVO(Exhibition exhibition) {
        ExhibitionVO vo = new ExhibitionVO();
        vo.setId(exhibition.getId());
        vo.setName(exhibition.getName());
        vo.setLocation(exhibition.getLocation());
        vo.setType(exhibition.getType());
        vo.setTargetArea(exhibition.getTargetArea());
        vo.setTargetAmount(exhibition.getTargetAmount());
        vo.setStartTime(exhibition.getStartTime());
        vo.setEndTime(exhibition.getEndTime());
        vo.setStatus(exhibition.getStatus());
        vo.setStatusText(resolveStatusText(exhibition.getStatus()));
        vo.setRemark(exhibition.getRemark());
        // 公网/运营字段：与 entity 1:1 透传，编辑表单回填用
        vo.setDescription(exhibition.getDescription());
        vo.setHighlights(exhibition.getHighlights());
        vo.setActualAttendance(exhibition.getActualAttendance());
        vo.setViewCount(exhibition.getViewCount());
        vo.setCreatedTime(exhibition.getCreatedTime());
        vo.setUpdatedTime(exhibition.getUpdatedTime());

        // 场馆信息
        vo.setVenueId(exhibition.getVenueId());
        if (exhibition.getVenueId() != null) {
            var venue = venueService.getById(exhibition.getVenueId());
            if (venue != null) {
                vo.setVenueName(venue.getName());
            }
        }
        // 展会分类信息
        vo.setTypeId(exhibition.getTypeId());
        if (exhibition.getTypeId() != null) {
            var exType = exhibitionTypeService.getById(exhibition.getTypeId());
            if (exType != null) {
                vo.setTypeName(exType.getName());
            }
        }
        // 报名与展位信息
        vo.setBannerImage(exhibition.getBannerImage());
        vo.setRegistrationStatus(exhibition.getRegistrationStatus());
        vo.setRegistrationDeadline(exhibition.getRegistrationDeadline() != null
                ? exhibition.getRegistrationDeadline().toString() : null);
        vo.setBoothCount(exhibition.getBoothCount());
        vo.setAvailableBoothCount(exhibition.getAvailableBoothCount());
        return vo;
    }

    private String resolveStatusText(String status) {
        if (!StringUtils.hasText(status)) {
            return "";
        }

        return ExhibitionStatusEnum.resolveText(status);
    }

    private void validateStatus(String status) {
        if (!StringUtils.hasText(status) || !ExhibitionStatusEnum.contains(status)) {
            throw new BusinessException("展会状态不合法");
        }
    }

    /**
     * 根据场馆所在国家，强制对齐展会类型（国内展会 / 国外展会）。
     *
     * 业务上，“随行人员”、“签证提醒”等功能仅适用于国外展会，这里是防止表单提交
     * 时填写错误（比如场馆选了深圳但类型选了“国外展会”）导致下游逻辑错乱。
     *
     * 规则：
     * - 场馆 country = '中国' → 展会 type = '国内展会'
     * - 场馆 country != '中国' → 展会 type = '国外展会'
     * - 未关联场馆时：保留表单提交的原值（让用户手动选择）
     */
    private void alignExhibitionTypeWithVenue(Exhibition exhibition) {
        if (exhibition.getVenueId() == null) {
            return;
        }
        var venue = venueService.getById(exhibition.getVenueId());
        if (venue == null || !StringUtils.hasText(venue.getCountry())) {
            return;
        }
        boolean domestic = "中国".equals(venue.getCountry().trim());
        exhibition.setType(domestic ? "国内展会" : "国外展会");
    }

    /**
     * 自动关闭超过报名截止日期的展会报名状态。
     *
     * 触发条件：
     * - registration_status = OPEN
     * - registration_deadline IS NOT NULL
     * - registration_deadline < 今天
     *
     * 执行后会以一次 UPDATE 将该状态同步为 CLOSED，幂等、安全、多次调用不会重复出错。
     * 仅供企业门户查询路径调用，避免依赖定时任务才能让状态生效。
     */
    private void autoCloseExpiredRegistrations() {
        LocalDate today = LocalDate.now();
        LambdaUpdateWrapper<Exhibition> update = new LambdaUpdateWrapper<>();
        update.eq(Exhibition::getRegistrationStatus, "OPEN")
                .isNotNull(Exhibition::getRegistrationDeadline)
                .lt(Exhibition::getRegistrationDeadline, today)
                .set(Exhibition::getRegistrationStatus, "CLOSED");
        exhibitionMapper.update(null, update);
    }

    @Override
    public List<ExhibitionExcelData> getExportData() {
        List<Exhibition> list = exhibitionMapper.selectList(
                new LambdaQueryWrapper<Exhibition>().orderByDesc(Exhibition::getCreatedTime)
        );
        return list.stream().map(e -> {
            ExhibitionExcelData data = new ExhibitionExcelData();
            data.setName(e.getName());
            data.setLocation(e.getLocation());
            data.setType(e.getType());
            data.setTargetArea(e.getTargetArea());
            data.setTargetAmount(e.getTargetAmount());
            data.setStatus(resolveStatusText(e.getStatus()));
            data.setRemark(e.getRemark());
            return data;
        }).toList();
    }

    @Override
    public List<ExhibitionVO> listByRegistrationStatus(String registrationStatus) {
        // 企业门户查询前惰性关闭过期报名，避免超过截止日期仍显示为报名中
        autoCloseExpiredRegistrations();
        LambdaQueryWrapper<Exhibition> queryWrapper = new LambdaQueryWrapper<>();
        // 按报名状态筛选（为空则不限报名状态）
        if (StringUtils.hasText(registrationStatus)) {
            queryWrapper.eq(Exhibition::getRegistrationStatus, registrationStatus);
        }
        // 企业门户不展示已结束的展会
        queryWrapper.ne(Exhibition::getStatus, ExhibitionStatusEnum.FINISHED.name());
        // 即将开展的优先展示：开始时间升序，开始时间为空的排到最后
        queryWrapper.orderByAsc(Exhibition::getStartTime).orderByDesc(Exhibition::getCreatedTime);
        List<Exhibition> list = exhibitionMapper.selectList(queryWrapper);
        return list.stream().map(this::toVO).toList();
    }

    @Override
    public PageResult<ExhibitionVO> historyPage(ExhibitionPageQueryDTO queryDTO) {
        long current = queryDTO.getCurrent() == null ? 1L : queryDTO.getCurrent();
        long size = queryDTO.getSize() == null ? 10L : queryDTO.getSize();

        Page<Exhibition> page = new Page<>(current, size);
        LambdaQueryWrapper<Exhibition> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.like(StringUtils.hasText(queryDTO.getKeyword()), Exhibition::getName, queryDTO.getKeyword())
                .eq(StringUtils.hasText(queryDTO.getType()), Exhibition::getType, queryDTO.getType())
                .in(Exhibition::getStatus, "FINISHED", "CANCELLED") // 只查询已完成或已取消的展会
                .orderByDesc(Exhibition::getUpdatedTime);

        Page<Exhibition> resultPage = exhibitionMapper.selectPage(page, queryWrapper);
        List<ExhibitionVO> records = resultPage.getRecords().stream().map(this::toHistoryVO).toList();
        return new PageResult<>(records, resultPage.getTotal(), resultPage.getCurrent(), resultPage.getSize());
    }

    @Override
    public ExhibitionVO historyDetail(Long id) {
        Exhibition exhibition = exhibitionMapper.selectById(id);
        if (exhibition == null) {
            throw new BusinessException("展会信息不存在");
        }
        
        // 检查是否为历史展会
        if (!"FINISHED".equals(exhibition.getStatus()) && !"CANCELLED".equals(exhibition.getStatus())) {
            throw new BusinessException("该展会不是历史展会");
        }

        ExhibitionVO vo = toHistoryVO(exhibition);
        
        // 获取参展企业信息
        ParticipationPageQueryDTO participationQuery = new ParticipationPageQueryDTO();
        participationQuery.setExhibitionName(exhibition.getName());
        participationQuery.setCurrent(1);
        participationQuery.setSize(1000); // 获取所有参展企业
        
        PageResult<ParticipationVO> participationResult = participationService.page(participationQuery);
        vo.setParticipations(participationResult.getRecords());
        
        return vo;
    }

    /**
     * 复制历史展会为新展会
     *
     * 修复点：
     *   原实现只 set 了基础字段（name/location/type/targetArea 等），
     *   遗漏了 venueId / typeId / bannerImage / registrationStatus / registrationDeadline，
     *   导致复制出的新展会：
     *     - 没有场馆 → 不会自动生成展位 → 公开门户预约功能直接断
     *     - 没有 banner → 公开页缩略图变默认占位
     *     - 没有报名状态/截止时间 → 预约逻辑可能误判
     *   现改为复用 save() 同款逻辑：BeanUtils.copyProperties + alignExhibitionTypeWithVenue
     *   + 默认报名状态 + 关联场馆时自动初始化展位
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void copyFromHistory(Long historyId, ExhibitionSaveDTO saveDTO) {
        Exhibition historyExhibition = exhibitionMapper.selectById(historyId);
        if (historyExhibition == null) {
            throw new BusinessException("历史展会信息不存在");
        }

        // 检查是否为历史展会（只允许从已完成/已取消的展会复制）
        if (!"FINISHED".equals(historyExhibition.getStatus()) && !"CANCELLED".equals(historyExhibition.getStatus())) {
            throw new BusinessException("该展会不是历史展会，无法复制");
        }

        // 校验新展会状态合法性
        validateStatus(saveDTO.getStatus());

        // 用 BeanUtils 一次性拷贝所有同名字段，避免遗漏（核心修复）
        Exhibition newExhibition = new Exhibition();
        BeanUtils.copyProperties(saveDTO, newExhibition);

        // 前端复制弹窗只包含基础字段（name/location/type/targetArea/targetAmount/dateRange/status/remark），
        // 未暴露场馆/类型/banner/报名截止 4 项扩展字段。
        // 这里从历史展会继承作为合理默认值——用户没改的字段沿用原值，
        // 既保证了"复制"语义的完整性，又不强迫前端暴露所有字段
        if (newExhibition.getVenueId() == null) {
            newExhibition.setVenueId(historyExhibition.getVenueId());
        }
        if (newExhibition.getTypeId() == null) {
            newExhibition.setTypeId(historyExhibition.getTypeId());
        }
        if (!StringUtils.hasText(newExhibition.getBannerImage())) {
            newExhibition.setBannerImage(historyExhibition.getBannerImage());
        }

        // 根据场馆所在国家自动对齐展会类型，与 save() 保持一致
        alignExhibitionTypeWithVenue(newExhibition);

        // 报名截止日期：开展前 3 天自动算；缺失开始时间则取 DTO 显式传值
        if (newExhibition.getStartTime() != null) {
            newExhibition.setRegistrationDeadline(newExhibition.getStartTime().toLocalDate().minusDays(3));
        } else if (StringUtils.hasText(saveDTO.getRegistrationDeadline())) {
            newExhibition.setRegistrationDeadline(java.time.LocalDate.parse(saveDTO.getRegistrationDeadline()));
        }

        // 默认报名状态为开放报名
        if (!StringUtils.hasText(newExhibition.getRegistrationStatus())) {
            newExhibition.setRegistrationStatus("OPEN");
        }

        exhibitionMapper.insert(newExhibition);

        // 关联场馆时自动初始化展位数据，与 save() 保持一致
        if (newExhibition.getVenueId() != null) {
            exhibitionBoothService.initExhibitionBooths(newExhibition.getId(), newExhibition.getVenueId());
        }

        // 发送通知：新展会发布
        notificationService.createBizNotification(
            "NOTICE",
            "新展会发布（历史复制）",
            String.format("基于历史展会复制创建了新展会【%s】，欢迎各部门开始招展筹备。", newExhibition.getName()),
            "EXHIBITION",
            newExhibition.getId()
        );
    }

    /**
     * 转换为历史展会VO，包含统计信息
     */
    private ExhibitionVO toHistoryVO(Exhibition exhibition) {
        ExhibitionVO vo = toVO(exhibition);
        
        // 获取参展统计信息
        ParticipationPageQueryDTO participationQuery = new ParticipationPageQueryDTO();
        participationQuery.setExhibitionName(exhibition.getName());
        participationQuery.setCurrent(1);
        participationQuery.setSize(1000);
        
        PageResult<ParticipationVO> participationResult = participationService.page(participationQuery);
        List<ParticipationVO> participations = participationResult.getRecords();
        
        // 计算统计数据
        Integer totalEnterprises = participations.size();
        Double totalArea = participations.stream()
                .mapToDouble(p -> parseNumber(p.getBoothArea()))
                .sum();
        Double totalRevenue = participations.stream()
                .mapToDouble(p -> parseNumber(p.getReceivedAmount()))
                .sum();
        
        // 设置统计信息到VO中
        vo.setTotalEnterprises(totalEnterprises);
        vo.setTotalArea(totalArea);
        vo.setTotalRevenue(totalRevenue);
        
        return vo;
    }

    /**
     * 解析数字字符串，处理可能的异常和单位符号
     */
    private double parseNumber(String numberStr) {
        if (!StringUtils.hasText(numberStr)) {
            return 0.0;
        }
        try {
            // 移除可能的单位符号（㎡、元、￥等）
            String cleanNumber = numberStr.replaceAll("[^0-9.]", "");
            if (!StringUtils.hasText(cleanNumber)) {
                return 0.0;
            }
            return Double.parseDouble(cleanNumber);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * 验证展会是否可以标记为完成（检查收款状态）
     */
    @Override
    public boolean canMarkAsFinished(Long exhibitionId) {
        Exhibition exhibition = exhibitionMapper.selectById(exhibitionId);
        if (exhibition == null) {
            return false;
        }

        // 获取该展会的所有参展企业
        ParticipationPageQueryDTO participationQuery = new ParticipationPageQueryDTO();
        participationQuery.setExhibitionName(exhibition.getName());
        participationQuery.setCurrent(1);
        participationQuery.setSize(1000);

        PageResult<ParticipationVO> participationResult = participationService.page(participationQuery);
        List<ParticipationVO> participations = participationResult.getRecords();

        // 检查每个企业的收款状态
        for (ParticipationVO participation : participations) {
            // 查询payment表获取准确的收款信息
            PaymentVO payment = paymentService.findByEnterpriseAndExhibition(
                participation.getEnterpriseName(), 
                exhibition.getName()
            );
            
            if (payment == null) {
                // 如果没有收款记录，认为未收款
                return false;
            }
            
            // 比较已收金额和应收金额
            double receivableAmount = parseNumber(payment.getReceivableAmount());
            double receivedAmount = parseNumber(payment.getReceivedAmount());
            
            // 如果已收金额小于应收金额，认为未收齐
            if (receivedAmount < receivableAmount) {
                return false;
            }
        }

        return true; // 所有企业都已收款
    }

    /**
     * 获取未收齐款项的企业列表
     */
    @Override
    public List<String> getUnpaidEnterprises(Long exhibitionId) {
        Exhibition exhibition = exhibitionMapper.selectById(exhibitionId);
        if (exhibition == null) {
            return new ArrayList<>();
        }

        List<String> unpaidEnterprises = new ArrayList<>();

        // 获取该展会的所有参展企业
        ParticipationPageQueryDTO participationQuery = new ParticipationPageQueryDTO();
        participationQuery.setExhibitionName(exhibition.getName());
        participationQuery.setCurrent(1);
        participationQuery.setSize(1000);

        PageResult<ParticipationVO> participationResult = participationService.page(participationQuery);
        List<ParticipationVO> participations = participationResult.getRecords();

        // 检查每个企业的收款状态
        for (ParticipationVO participation : participations) {
            // 查询payment表获取准确的收款信息
            PaymentVO payment = paymentService.findByEnterpriseAndExhibition(
                participation.getEnterpriseName(), 
                exhibition.getName()
            );
            
            if (payment == null) {
                // 如果没有收款记录，认为未收款
                unpaidEnterprises.add(participation.getEnterpriseName());
                continue;
            }
            
            // 比较已收金额和应收金额
            double receivableAmount = parseNumber(payment.getReceivableAmount());
            double receivedAmount = parseNumber(payment.getReceivedAmount());
            
            // 如果已收金额小于应收金额，认为未收齐
            if (receivedAmount < receivableAmount) {
                unpaidEnterprises.add(participation.getEnterpriseName());
            }
        }

        return unpaidEnterprises;
    }
}
