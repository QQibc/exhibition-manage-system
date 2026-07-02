package com.enterprise.exhibition.venue.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.enterprise.exhibition.exhibition.entity.Exhibition;
import com.enterprise.exhibition.exhibition.mapper.ExhibitionMapper;
import com.enterprise.exhibition.venue.dto.BoothReservationDTO;
import com.enterprise.exhibition.venue.entity.Booth;
import com.enterprise.exhibition.venue.entity.ExhibitionBooth;
import com.enterprise.exhibition.venue.entity.Venue;
import com.enterprise.exhibition.venue.mapper.BoothMapper;
import com.enterprise.exhibition.venue.mapper.ExhibitionBoothMapper;
import com.enterprise.exhibition.venue.mapper.VenueMapper;
import com.enterprise.exhibition.venue.service.ExhibitionBoothService;
import com.enterprise.exhibition.venue.vo.ReservationVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 展会展位服务实现类
 */
@Service
public class ExhibitionBoothServiceImpl extends ServiceImpl<ExhibitionBoothMapper, ExhibitionBooth> implements ExhibitionBoothService {

    @Autowired
    private ExhibitionBoothMapper exhibitionBoothMapper;

    @Autowired
    private BoothMapper boothMapper;

    @Autowired
    private ExhibitionMapper exhibitionMapper;

    @Autowired
    private VenueMapper venueMapper;

    @Autowired
    private com.enterprise.exhibition.payment.mapper.PaymentMapper paymentMapper;

    @Autowired
    private com.enterprise.exhibition.participation.mapper.ParticipationMapper participationMapper;

    @Autowired
    private com.enterprise.exhibition.system.service.NotificationService notificationService;

    /** 定金比例：40% */
    private static final java.math.BigDecimal DEPOSIT_RATE = new java.math.BigDecimal("0.40");

    /**
     * 企业预约单个展位（兼容旧入口）
     * 预约时直接扣缴40%定金，生成 DEPOSIT_RECEIVED 收款记录
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExhibitionBooth reserveBooth(BoothReservationDTO dto, Long userId) {
        ExhibitionBooth eb = doReserveOne(dto, dto.getBoothId(), userId);

        // 更新展会可用展位数
        updateAvailableBoothCount(dto.getExhibitionId());

        // 通知管理员有新预约待审核
        Exhibition exhibition = exhibitionMapper.selectById(dto.getExhibitionId());
        String exhName = exhibition != null ? exhibition.getName() : "未知展会";
        notificationService.createBizNotification(
            "TODO",
            "新预约待审核",
            String.format("【%s】%s 预约了展位 %s，请及时审核",
                    dto.getEnterpriseName(), exhName, getBoothNoSafe(dto.getBoothId())),
            "RESERVATION",
            eb.getId()
        );

        return eb;
    }

    /**
     * 批量预约多个展位
     * 全部成功才提交事务；定金累加在企业+展会的同一条 Payment 上
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public java.util.List<ExhibitionBooth> reserveBooths(BoothReservationDTO dto, Long userId) {
        if (dto.getBoothIds() == null || dto.getBoothIds().isEmpty()) {
            throw new RuntimeException("请至少选择一个展位");
        }

        // 去重以防前端重复传入
        java.util.List<Long> boothIds = dto.getBoothIds().stream().distinct().toList();

        java.util.List<ExhibitionBooth> results = new java.util.ArrayList<>();
        for (Long boothId : boothIds) {
            results.add(doReserveOne(dto, boothId, userId));
        }

        // 仅刷新一次可用展位数与汇总通知
        updateAvailableBoothCount(dto.getExhibitionId());

        Exhibition exhibition = exhibitionMapper.selectById(dto.getExhibitionId());
        String exhName = exhibition != null ? exhibition.getName() : "未知展会";
        // 拼接展位编号便于管理员一眼看到批量预约范围
        String boothNos = results.stream()
                .map(eb -> getBoothNoSafe(eb.getBoothId()))
                .reduce((a, b) -> a + "、" + b).orElse("-");
        notificationService.createBizNotification(
            "TODO",
            "新预约待审核",
            String.format("【%s】%s 批量预约了 %d 个展位（%s），请及时审核",
                    dto.getEnterpriseName(), exhName, results.size(), boothNos),
            "RESERVATION",
            results.get(0).getId()
        );

        return results;
    }

    /**
     * 单展位预约的核心逻辑：校验 + 落库 + 累加定金收款
     * 抽取成私有方法供 reserveBooth/reserveBooths 复用
     */
    private ExhibitionBooth doReserveOne(BoothReservationDTO dto, Long boothId, Long userId) {
        if (boothId == null) {
            throw new RuntimeException("展位ID不能为空");
        }
        // 校验展会可预约状态（防止绕过前端直接调接口：已截止报名/已归档的展会不允许预约）
        Exhibition exhibitionCheck = exhibitionMapper.selectById(dto.getExhibitionId());
        if (exhibitionCheck == null) {
            throw new RuntimeException("展会不存在或已删除");
        }
        if (!"OPEN".equals(exhibitionCheck.getRegistrationStatus())) {
            throw new RuntimeException("该展会当前不处于报名中状态，无法预约");
        }
        if ("FINISHED".equals(exhibitionCheck.getStatus()) || "CANCELLED".equals(exhibitionCheck.getStatus())) {
            throw new RuntimeException("该展会已结束或已取消，无法预约");
        }
        // 检查展位是否可预约
        ExhibitionBooth existing = getOne(new LambdaQueryWrapper<ExhibitionBooth>()
                .eq(ExhibitionBooth::getExhibitionId, dto.getExhibitionId())
                .eq(ExhibitionBooth::getBoothId, boothId));

        if (existing != null
                && !"AVAILABLE".equals(existing.getStatus())
                && !"REJECTED".equals(existing.getStatus())
                && !"CANCELLED".equals(existing.getStatus())) {
            throw new RuntimeException("展位 " + getBoothNoSafe(boothId) + " 已被预约，请重新选择");
        }

        Booth booth = boothMapper.selectById(boothId);
        if (booth == null) {
            throw new RuntimeException("展位不存在");
        }

        ExhibitionBooth eb;
        if (existing != null) {
            eb = existing;
        } else {
            eb = new ExhibitionBooth();
            eb.setExhibitionId(dto.getExhibitionId());
            eb.setBoothId(boothId);
            eb.setPrice(booth.getBasePrice());
        }

        eb.setStatus("RESERVED");
        // 展位级付款进度：预约后即为「定金已收」
        eb.setPaymentStatus("DEPOSIT_RECEIVED");
        eb.setEnterpriseId(userId);
        eb.setEnterpriseName(dto.getEnterpriseName());
        eb.setContactPerson(dto.getContactPerson());
        eb.setContactPhone(dto.getContactPhone());
        eb.setReservedTime(LocalDateTime.now());
        // 重新预约时清理上一轮的确认时间
        // 拒绝原因保留：便于后台追溯上一轮拒绝原因（若需要完整历史，可后续引入历史表）
        eb.setConfirmedTime(null);

        saveOrUpdate(eb);

        // 预约时直接生成/累加40%定金收款记录
        createDepositPayment(eb);

        return eb;
    }

    /** 安全地拿展位编号文本，缺失时回退展位ID，避免通知文案出现 null */
    private String getBoothNoSafe(Long boothId) {
        if (boothId == null) return "-";
        Booth b = boothMapper.selectById(boothId);
        return b != null && b.getBoothNo() != null ? b.getBoothNo() : ("#" + boothId);
    }

    /**
     * 取消预约（梯度规则）
     * <p>
     * 业务规则（现实展会预约的常见违约约束）：
     * <ul>
     *   <li>RESERVED（审核中）：允许取消，<b>全额退还定金</b>（冷静期 + 管理员尚未审核）</li>
     *   <li>SOLD（已审核通过）：允许取消，<b>定金不予退还</b>（展位已实际锁定，定金作为违约金没收）</li>
     *   <li>其他状态（CANCELLED/REJECTED）：禁止重复取消</li>
     * </ul>
     * 前端需在不同状态下给出对应强度的确认提示（尤其 SOLD 必须二次警告金额）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelReservation(Long exhibitionBoothId, Long userId) {
        ExhibitionBooth eb = getById(exhibitionBoothId);
        if (eb == null) {
            throw new RuntimeException("预约记录不存在");
        }

        // 只有预约人才能取消（越权校验）
        if (!eb.getEnterpriseId().equals(userId)) {
            throw new RuntimeException("无权取消此预约");
        }

        String status = eb.getStatus();
        if ("RESERVED".equals(status)) {
            // 审核前取消：全额退定金
            reverseDepositPayment(eb);
        } else if ("SOLD".equals(status)) {
            // 审核后取消：没收定金
            forfeitDepositPayment(eb);
        } else {
            throw new RuntimeException("当前状态不可取消");
        }

        // 统一置为 CANCELLED 并清空付款进度标记，保留企业信息用于审计
        eb.setStatus("CANCELLED");
        eb.setPaymentStatus(null);
        updateById(eb);

        // 更新展会可用展位数（SOLD 取消后该展位变回可用）
        updateAvailableBoothCount(eb.getExhibitionId());

        // 通知企业取消结果（文案按状态区分）
        Exhibition exhibition = exhibitionMapper.selectById(eb.getExhibitionId());
        String exhName = exhibition != null ? exhibition.getName() : "未知展会";
        String boothNo = getBoothNoSafe(eb.getBoothId());
        if ("SOLD".equals(status)) {
            java.math.BigDecimal boothPrice = eb.getPrice() != null ? eb.getPrice() : java.math.BigDecimal.ZERO;
            java.math.BigDecimal deposit = boothPrice.multiply(DEPOSIT_RATE).setScale(2, java.math.RoundingMode.HALF_UP);
            notificationService.createBizNotification(
                "NOTICE",
                "预约已取消（定金已没收）",
                String.format("您在【%s】预约的展位 %s 已取消，定金 ￥%s 按违约规则不予退还。",
                    exhName, boothNo, deposit.toPlainString()),
                "RESERVATION",
                eb.getId(),
                eb.getEnterpriseId()
            );
        } else {
            notificationService.createBizNotification(
                "NOTICE",
                "预约已取消",
                String.format("您在【%s】预约的展位 %s 已成功取消，定金已全额退回。",
                    exhName, boothNo),
                "RESERVATION",
                eb.getId(),
                eb.getEnterpriseId()
            );
        }

        return true;
    }

    /**
     * 已审核后取消：没收定金
     * <p>
     * 财务处理：
     * <ul>
     *   <li>从 payment 记录里扣减该展位的应收金额（receivableAmount -= boothPrice），
     *       表示该展位不再是欠款项</li>
     *   <li><b>不扣减</b> receivedAmount：企业已付的定金留在账上作为违约金收入</li>
     *   <li>remark 追加违约说明，便于财务追溯</li>
     *   <li>如果扣减后 receivable 降为 0（企业此单仅此一个展位），
     *       为避免出现「receivable=0 但 received&gt;0」的歧义记录，
     *       改为把 receivable 和 received 都保持，并把 paymentStatus 置为 COMPLETED
     *       （违约定金作为最终收入已到账）</li>
     * </ul>
     */
    private void forfeitDepositPayment(ExhibitionBooth eb) {
        Exhibition exhibition = exhibitionMapper.selectById(eb.getExhibitionId());
        String exhibitionName = exhibition != null ? exhibition.getName() : "未知展会";
        String enterpriseName = eb.getEnterpriseName();
        if (enterpriseName == null || enterpriseName.isEmpty()) return;

        com.enterprise.exhibition.payment.entity.Payment existing = paymentMapper.selectOne(
            new LambdaQueryWrapper<com.enterprise.exhibition.payment.entity.Payment>()
                .eq(com.enterprise.exhibition.payment.entity.Payment::getEnterpriseName, enterpriseName)
                .eq(com.enterprise.exhibition.payment.entity.Payment::getExhibitionName, exhibitionName)
        );
        if (existing == null) return;

        java.math.BigDecimal boothPrice = eb.getPrice() != null ? eb.getPrice() : java.math.BigDecimal.ZERO;
        java.math.BigDecimal deposit = boothPrice.multiply(DEPOSIT_RATE).setScale(2, java.math.RoundingMode.HALF_UP);
        String boothNo = getBoothNoSafe(eb.getBoothId());
        String forfeitNote = String.format("展位 %s 违约取消，没收定金 ￥%s",
            boothNo, deposit.toPlainString());

        // receivable 扣减该展位原价（该展位不再计入应收）
        java.math.BigDecimal newReceivable = existing.getReceivableAmount().subtract(boothPrice);
        // received 扣减到「只保留已收定金」：尾款若已付过，对应金额回退给下一笔核账
        // 这里保守处理——received 也只扣减超出定金之外的部分（通常 SOLD 阶段尚未付尾款，received 就是定金本身）
        java.math.BigDecimal newReceived = existing.getReceivedAmount().subtract(
            existing.getReceivedAmount().subtract(deposit).max(java.math.BigDecimal.ZERO)
        );

        // 拼接备注（保留历史）
        String oldRemark = existing.getRemark() == null ? "" : existing.getRemark();
        String newRemark = oldRemark.isEmpty() ? forfeitNote : oldRemark + " | " + forfeitNote;

        if (newReceivable.compareTo(java.math.BigDecimal.ZERO) <= 0) {
            // 只剩这一个展位：保留记录作为违约金收入，标记为 COMPLETED 便于财务归档
            existing.setReceivableAmount(deposit);
            existing.setReceivedAmount(deposit);
            existing.setCompletionRate(100);
            existing.setPaymentStatus("COMPLETED");
            existing.setRemark(newRemark + "（单笔没收定金已归档）");
            paymentMapper.updateById(existing);
        } else {
            existing.setReceivableAmount(newReceivable);
            existing.setReceivedAmount(newReceived.max(java.math.BigDecimal.ZERO));
            existing.setCompletionRate(calcRate(existing.getReceivedAmount(), newReceivable));
            existing.setRemark(newRemark);
            paymentMapper.updateById(existing);
        }
    }

    /**
     * 取消预约时回退定金：扣减收款记录中该展位对应的金额
     * 如果回退后应收金额为0，则直接删除收款记录
     */
    private void reverseDepositPayment(ExhibitionBooth eb) {
        Exhibition exhibition = exhibitionMapper.selectById(eb.getExhibitionId());
        String exhibitionName = exhibition != null ? exhibition.getName() : "未知展会";
        String enterpriseName = eb.getEnterpriseName();
        if (enterpriseName == null || enterpriseName.isEmpty()) return;

        com.enterprise.exhibition.payment.entity.Payment existing = paymentMapper.selectOne(
            new LambdaQueryWrapper<com.enterprise.exhibition.payment.entity.Payment>()
                .eq(com.enterprise.exhibition.payment.entity.Payment::getEnterpriseName, enterpriseName)
                .eq(com.enterprise.exhibition.payment.entity.Payment::getExhibitionName, exhibitionName)
        );
        if (existing == null) return;

        java.math.BigDecimal boothPrice = eb.getPrice() != null ? eb.getPrice() : java.math.BigDecimal.ZERO;
        java.math.BigDecimal deposit = boothPrice.multiply(DEPOSIT_RATE).setScale(2, java.math.RoundingMode.HALF_UP);

        java.math.BigDecimal newReceivable = existing.getReceivableAmount().subtract(boothPrice);
        java.math.BigDecimal newReceived = existing.getReceivedAmount().subtract(deposit);

        if (newReceivable.compareTo(java.math.BigDecimal.ZERO) <= 0) {
            // 全部退完，删除收款记录
            paymentMapper.deleteById(existing.getId());
        } else {
            existing.setReceivableAmount(newReceivable);
            existing.setReceivedAmount(newReceived.max(java.math.BigDecimal.ZERO));
            existing.setCompletionRate(calcRate(existing.getReceivedAmount(), newReceivable));
            paymentMapper.updateById(existing);
        }
    }

    /**
     * 审核通过预约
     * 状态变为 SOLD，更新收款状态为尾款待收，自动创建参展记录
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean approveReservation(Long exhibitionBoothId) {
        ExhibitionBooth eb = getById(exhibitionBoothId);
        if (eb == null) {
            throw new RuntimeException("预约记录不存在");
        }

        if (!"RESERVED".equals(eb.getStatus())) {
            throw new RuntimeException("当前状态不可审核");
        }

        eb.setStatus("SOLD");
        // 展位级付款进度：审核通过后进入「尾款待收」
        eb.setPaymentStatus("BALANCE_PENDING");
        eb.setConfirmedTime(LocalDateTime.now());
        boolean updated = updateById(eb);

        if (updated) {
            // 自动新增参展记录
            createOrUpdateParticipationRecord(eb);
            // 更新展会可用展位数
            updateAvailableBoothCount(eb.getExhibitionId());

            // 通知企业用户预约已通过
            Exhibition exhibition = exhibitionMapper.selectById(eb.getExhibitionId());
            String exhName = exhibition != null ? exhibition.getName() : "未知展会";
            notificationService.createBizNotification(
                "NOTICE",
                "预约审核通过",
                String.format("您在【%s】预约的展位已通过审核，请及时支付尾款", exhName),
                "RESERVATION",
                eb.getId(),
                eb.getEnterpriseId()
            );

            // 标记管理员的待审核通知为已处理
            notificationService.markAsProcessed("RESERVATION", eb.getId());
        }

        return updated;
    }

    /**
     * 预约时生成40%定金收款记录
     * 如果该企业+展会已有收款记录，则累加；否则新建
     */
    private void createDepositPayment(ExhibitionBooth eb) {
        Exhibition exhibition = exhibitionMapper.selectById(eb.getExhibitionId());
        String exhibitionName = exhibition != null ? exhibition.getName() : "未知展会";
        String enterpriseName = eb.getEnterpriseName();
        if (enterpriseName == null || enterpriseName.isEmpty()) return;

        java.math.BigDecimal boothPrice = eb.getPrice() != null ? eb.getPrice() : java.math.BigDecimal.ZERO;
        // 定金 = 展位价格 × 40%
        java.math.BigDecimal deposit = boothPrice.multiply(DEPOSIT_RATE).setScale(2, java.math.RoundingMode.HALF_UP);

        // 查询是否已有收款记录（企业可能预约多个展位）
        com.enterprise.exhibition.payment.entity.Payment existing = paymentMapper.selectOne(
            new LambdaQueryWrapper<com.enterprise.exhibition.payment.entity.Payment>()
                .eq(com.enterprise.exhibition.payment.entity.Payment::getEnterpriseName, enterpriseName)
                .eq(com.enterprise.exhibition.payment.entity.Payment::getExhibitionName, exhibitionName)
        );

        if (existing != null) {
            // 累加应收金额和已收定金
            java.math.BigDecimal newReceivable = existing.getReceivableAmount().add(boothPrice);
            java.math.BigDecimal newReceived = existing.getReceivedAmount().add(deposit);
            existing.setReceivableAmount(newReceivable);
            existing.setReceivedAmount(newReceived);
            existing.setCompletionRate(calcRate(newReceived, newReceivable));
            paymentMapper.updateById(existing);
        } else {
            com.enterprise.exhibition.payment.entity.Payment payment = new com.enterprise.exhibition.payment.entity.Payment();
            payment.setEnterpriseName(enterpriseName);
            payment.setExhibitionName(exhibitionName);
            payment.setReceivableAmount(boothPrice);
            payment.setReceivedAmount(deposit);
            payment.setCompletionRate(calcRate(deposit, boothPrice));
            payment.setPaymentStatus("DEPOSIT_RECEIVED");
            payment.setRemark("展位预约自动生成（含40%定金）");
            paymentMapper.insert(payment);
        }
    }

    /**
     * 审核通过后自动创建/更新参展记录
     * 多展位场景下，参展面积需要按同企业同展会已确认(SOLD)的展位面积累加
     */
    private void createOrUpdateParticipationRecord(ExhibitionBooth eb) {
        Exhibition exhibition = exhibitionMapper.selectById(eb.getExhibitionId());
        String exhibitionName = exhibition != null ? exhibition.getName() : "未知展会";
        String enterpriseName = eb.getEnterpriseName();
        if (enterpriseName == null || enterpriseName.isEmpty()) return;

        // 查询或创建参展记录
        com.enterprise.exhibition.participation.entity.Participation p = participationMapper.selectOne(
            new LambdaQueryWrapper<com.enterprise.exhibition.participation.entity.Participation>()
                .eq(com.enterprise.exhibition.participation.entity.Participation::getEnterpriseName, enterpriseName)
                .eq(com.enterprise.exhibition.participation.entity.Participation::getExhibitionName, exhibitionName)
        );
        boolean isNew = false;
        if (p == null) {
            isNew = true;
            p = new com.enterprise.exhibition.participation.entity.Participation();
            p.setEnterpriseName(enterpriseName);
            p.setExhibitionName(exhibitionName);
            p.setStatus("CONFIRMED");
            p.setRemark("展位预约审核通过自动创建");
        }

        // 计算参展面积：统计该企业在该展会已确认(SOLD)的所有展位面积之和
        java.util.List<ExhibitionBooth> confirmedBooths = list(
            new LambdaQueryWrapper<ExhibitionBooth>()
                .eq(ExhibitionBooth::getExhibitionId, eb.getExhibitionId())
                .eq(ExhibitionBooth::getEnterpriseId, eb.getEnterpriseId())
                .eq(ExhibitionBooth::getStatus, "SOLD")
        );
        java.math.BigDecimal totalArea = java.math.BigDecimal.ZERO;
        for (ExhibitionBooth ceb : confirmedBooths) {
            Booth booth = boothMapper.selectById(ceb.getBoothId());
            if (booth != null && booth.getArea() != null) {
                totalArea = totalArea.add(booth.getArea());
            }
        }
        p.setBoothArea(totalArea.toPlainString());

        // 同步聚合收款记录中的已收金额与收款状态
        com.enterprise.exhibition.payment.entity.Payment payment = paymentMapper.selectOne(
            new LambdaQueryWrapper<com.enterprise.exhibition.payment.entity.Payment>()
                .eq(com.enterprise.exhibition.payment.entity.Payment::getEnterpriseName, enterpriseName)
                .eq(com.enterprise.exhibition.payment.entity.Payment::getExhibitionName, exhibitionName)
        );
        if (payment != null) {
            p.setReceivedAmount(payment.getReceivedAmount() != null
                ? payment.getReceivedAmount().toPlainString() : "0");
            p.setPaymentStatus(payment.getPaymentStatus());
        } else {
            p.setReceivedAmount("0");
            // 理论上不会为空（预约即生成定金），兜底保持定金已收
            p.setPaymentStatus("DEPOSIT_RECEIVED");
        }

        if (isNew) {
            participationMapper.insert(p);
        } else {
            participationMapper.updateById(p);
        }
    }

    /** 计算完成率百分比 */
    private int calcRate(java.math.BigDecimal received, java.math.BigDecimal receivable) {
        if (receivable.compareTo(java.math.BigDecimal.ZERO) <= 0) return 0;
        return received.multiply(java.math.BigDecimal.valueOf(100))
            .divide(receivable, 0, java.math.RoundingMode.HALF_UP).intValue();
    }

    /**
     * 拒绝预约
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean rejectReservation(Long exhibitionBoothId, String rejectReason) {
        ExhibitionBooth eb = getById(exhibitionBoothId);
        if (eb == null) {
            throw new RuntimeException("预约记录不存在");
        }

        if (!"RESERVED".equals(eb.getStatus())) {
            throw new RuntimeException("当前状态不可拒绝");
        }

        // 拒绝前先回退定金收款
        reverseDepositPayment(eb);

        // 设置为拒绝状态，保留企业信息便于审核记录追溯
        eb.setStatus("REJECTED");
        // 拒绝后清空展位级付款进度
        eb.setPaymentStatus(null);
        eb.setRejectReason(rejectReason);

        updateById(eb);

        // 通知企业用户预约被拒绝
        Exhibition exhibition = exhibitionMapper.selectById(eb.getExhibitionId());
        String exhName = exhibition != null ? exhibition.getName() : "未知展会";
        notificationService.createBizNotification(
            "NOTICE",
            "预约被拒绝",
            String.format("您在【%s】预约的展位已被拒绝，原因：%s", exhName, rejectReason),
            "RESERVATION",
            eb.getId(),
            eb.getEnterpriseId()
        );

        // 标记管理员的待审核通知为已处理
        notificationService.markAsProcessed("RESERVATION", eb.getId());

        return true;
    }

    /**
     * 获取企业的预约列表
     */
    @Override
    public List<ReservationVO> listByEnterpriseUser(Long userId) {
        List<ExhibitionBooth> list = exhibitionBoothMapper.selectByEnterpriseId(userId);
        return convertToVOList(list);
    }

    /**
     * 获取所有预约记录（含已通过/已拒绝/已取消）
     */
    @Override
    public List<ReservationVO> listPendingReservations() {
        List<ExhibitionBooth> list = list(new LambdaQueryWrapper<ExhibitionBooth>()
                .in(ExhibitionBooth::getStatus, "RESERVED", "SOLD", "REJECTED", "CANCELLED")
                .orderByDesc(ExhibitionBooth::getReservedTime));
        return convertToVOList(list);
    }

    /**
     * 初始化展会的展位状态
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void initExhibitionBooths(Long exhibitionId, Long venueId) {
        // 获取场馆的所有展位
        List<Booth> booths = boothMapper.selectByVenueId(venueId);

        // 为每个展位创建初始状态
        for (Booth booth : booths) {
            ExhibitionBooth eb = new ExhibitionBooth();
            eb.setExhibitionId(exhibitionId);
            eb.setBoothId(booth.getId());
            eb.setStatus("AVAILABLE");
            eb.setPrice(booth.getBasePrice());
            save(eb);
        }

        // 更新展会的展位数量
        Exhibition exhibition = exhibitionMapper.selectById(exhibitionId);
        if (exhibition != null) {
            exhibition.setBoothCount(booths.size());
            exhibition.setAvailableBoothCount(booths.size());
            exhibitionMapper.updateById(exhibition);
        }
    }

    /**
     * 企业用户支付尾款
     * 将收款记录的已收金额补齐为应收金额，状态改为 COMPLETED，同步参展记录
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean payBalance(Long exhibitionBoothId, Long userId) {
        ExhibitionBooth eb = getById(exhibitionBoothId);
        if (eb == null) {
            throw new RuntimeException("预约记录不存在");
        }
        if (!eb.getEnterpriseId().equals(userId)) {
            throw new RuntimeException("无权操作此记录");
        }
        if (!"SOLD".equals(eb.getStatus())) {
            throw new RuntimeException("当前状态不可支付尾款");
        }
        // 展位级付款进度防重复：已 COMPLETED 不允许重复付款
        if ("COMPLETED".equals(eb.getPaymentStatus())) {
            throw new RuntimeException("该展位尾款已付清");
        }

        Exhibition exhibition = exhibitionMapper.selectById(eb.getExhibitionId());
        String exhibitionName = exhibition != null ? exhibition.getName() : "未知展会";
        String enterpriseName = eb.getEnterpriseName();

        // 该展位的尾款金额 = 展位价格 × 60%
        java.math.BigDecimal boothPrice = eb.getPrice() != null ? eb.getPrice() : java.math.BigDecimal.ZERO;
        java.math.BigDecimal balance = boothPrice.subtract(boothPrice.multiply(DEPOSIT_RATE))
                .setScale(2, java.math.RoundingMode.HALF_UP);

        // 在企业+展会聚合的 Payment 记录上只补当前展位的尾款，不一锁定整单 COMPLETED
        // 只有当该企业在该展会的所有展位都补齐尾款后，received 才会 >= receivable
        com.enterprise.exhibition.payment.entity.Payment payment = paymentMapper.selectOne(
            new LambdaQueryWrapper<com.enterprise.exhibition.payment.entity.Payment>()
                .eq(com.enterprise.exhibition.payment.entity.Payment::getEnterpriseName, enterpriseName)
                .eq(com.enterprise.exhibition.payment.entity.Payment::getExhibitionName, exhibitionName)
        );
        if (payment != null) {
            java.math.BigDecimal receivable = payment.getReceivableAmount() != null
                    ? payment.getReceivableAmount() : java.math.BigDecimal.ZERO;
            java.math.BigDecimal received = payment.getReceivedAmount() != null
                    ? payment.getReceivedAmount() : java.math.BigDecimal.ZERO;
            // 補差额：避免重复调用造成超收
            java.math.BigDecimal newReceived = received.add(balance).min(receivable);
            payment.setReceivedAmount(newReceived);
            payment.setCompletionRate(calcRate(newReceived, receivable));
            // 整单付清才推进为 COMPLETED，否则保持 BALANCE_PENDING
            if (newReceived.compareTo(receivable) >= 0) {
                payment.setPaymentStatus("COMPLETED");
                payment.setRemark("企业全部展位尾款付清");
            } else {
                payment.setPaymentStatus("BALANCE_PENDING");
                payment.setRemark(String.format("企业补付展位尾款，剩余应收：%s",
                        receivable.subtract(newReceived).toPlainString()));
            }
            paymentMapper.updateById(payment);
        }

        // 展位级付款进度推进为 COMPLETED
        eb.setPaymentStatus("COMPLETED");
        updateById(eb);

        // 同步参展记录的收款状态：只有当企业+展会聚合的 Payment 也 COMPLETED 才同步
        if (payment != null && "COMPLETED".equals(payment.getPaymentStatus())) {
            com.enterprise.exhibition.participation.entity.Participation p = participationMapper.selectOne(
                new LambdaQueryWrapper<com.enterprise.exhibition.participation.entity.Participation>()
                    .eq(com.enterprise.exhibition.participation.entity.Participation::getEnterpriseName, enterpriseName)
                    .eq(com.enterprise.exhibition.participation.entity.Participation::getExhibitionName, exhibitionName)
            );
            if (p != null) {
                p.setPaymentStatus("COMPLETED");
                p.setReceivedAmount(payment.getReceivableAmount().toPlainString());
                participationMapper.updateById(p);
            }
        }

        return true;
    }

    /**
     * 更新展会可用展位数
     */
    private void updateAvailableBoothCount(Long exhibitionId) {
        int availableCount = exhibitionBoothMapper.countAvailableByExhibitionId(exhibitionId);
        exhibitionMapper.update(null, new LambdaUpdateWrapper<Exhibition>()
                .eq(Exhibition::getId, exhibitionId)
                .set(Exhibition::getAvailableBoothCount, availableCount));
    }

    /**
     * 转换为VO列表
     */
    private List<ReservationVO> convertToVOList(List<ExhibitionBooth> list) {
        if (list == null || list.isEmpty()) {
            return new ArrayList<>();
        }

        // 批量获取展会信息
        List<Long> exhibitionIds = list.stream()
                .map(ExhibitionBooth::getExhibitionId)
                .distinct()
                .collect(Collectors.toList());
        // 注意：selectBatchIds 在 @TableLogic 模式下会自动加 WHERE deleted=0
        // 因此已软删的展会拿不到 → 挂在它上面的预约会被下面的过滤逻辑剔除
        Map<Long, Exhibition> exhibitionMap = exhibitionMapper.selectBatchIds(exhibitionIds)
                .stream()
                .collect(Collectors.toMap(Exhibition::getId, e -> e));

        // 关键过滤：挂在「已软删展会」上的预约不再返回
        // 业务理由：展会已下架，企业不该再看到这些不可执行（actionable）的记录，
        // 否则会污染待付尾款统计、状态饼图等。原始数据仍在数据库里作为审计痕迹。
        list = list.stream()
                .filter(eb -> exhibitionMap.containsKey(eb.getExhibitionId()))
                .collect(Collectors.toList());
        if (list.isEmpty()) {
            return new ArrayList<>();
        }

        // 批量获取展位信息
        List<Long> boothIds = list.stream()
                .map(ExhibitionBooth::getBoothId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Booth> boothMap = boothMapper.selectBatchIds(boothIds)
                .stream()
                .collect(Collectors.toMap(Booth::getId, b -> b));

        // 批量获取场馆信息
        List<Long> venueIds = exhibitionMap.values().stream()
                .map(Exhibition::getVenueId)
                .filter(v -> v != null)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Venue> venueMap = venueIds.isEmpty() ? Map.of() :
                venueMapper.selectBatchIds(venueIds)
                        .stream()
                        .collect(Collectors.toMap(Venue::getId, v -> v));

        // 组装VO
        List<ReservationVO> result = new ArrayList<>();
        for (ExhibitionBooth eb : list) {
            ReservationVO vo = new ReservationVO();
            vo.setId(eb.getId());
            vo.setExhibitionId(eb.getExhibitionId());
            vo.setBoothId(eb.getBoothId());
            vo.setStatus(eb.getStatus());
            vo.setPrice(eb.getPrice());
            vo.setEnterpriseId(eb.getEnterpriseId());
            vo.setEnterpriseName(eb.getEnterpriseName());
            vo.setContactPerson(eb.getContactPerson());
            vo.setContactPhone(eb.getContactPhone());
            vo.setReservedTime(eb.getReservedTime());
            vo.setConfirmedTime(eb.getConfirmedTime());
            vo.setRejectReason(eb.getRejectReason());

            // 填充展会信息
            Exhibition exhibition = exhibitionMap.get(eb.getExhibitionId());
            if (exhibition != null) {
                vo.setExhibitionName(exhibition.getName());
                vo.setExhibitionLocation(exhibition.getLocation());
                vo.setExhibitionStartTime(exhibition.getStartTime());
                vo.setExhibitionType(exhibition.getType());

                // 填充场馆信息
                if (exhibition.getVenueId() != null) {
                    Venue venue = venueMap.get(exhibition.getVenueId());
                    if (venue != null) {
                        vo.setVenueName(venue.getName());
                    }
                }
            }

            // 填充展位信息
            Booth booth = boothMap.get(eb.getBoothId());
            if (booth != null) {
                vo.setBoothNo(booth.getBoothNo());
                vo.setBoothType(booth.getBoothType());
                vo.setBoothArea(booth.getArea());
            }

            // 付款状态直接读展位级 paymentStatus，避免多展位企业误报「已付清」
            vo.setPaymentStatus(eb.getPaymentStatus());

            result.add(vo);
        }

        return result;
    }
}
