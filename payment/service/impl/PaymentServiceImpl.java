package com.enterprise.exhibition.payment.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.exhibition.common.enums.PaymentStatusEnum;
import com.enterprise.exhibition.common.exception.BusinessException;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.exhibition.entity.Exhibition;
import com.enterprise.exhibition.exhibition.mapper.ExhibitionMapper;
import com.enterprise.exhibition.payment.dto.PaymentPageQueryDTO;
import com.enterprise.exhibition.payment.dto.PaymentSaveDTO;
import com.enterprise.exhibition.payment.dto.PaymentStatusDTO;
import com.enterprise.exhibition.payment.dto.PaymentUpdateDTO;
import com.enterprise.exhibition.payment.entity.Payment;
import com.enterprise.exhibition.payment.excel.PaymentExcelData;
import com.enterprise.exhibition.payment.mapper.PaymentMapper;
import com.enterprise.exhibition.payment.service.PaymentService;
import com.enterprise.exhibition.payment.vo.PaymentVO;
import com.enterprise.exhibition.payment.vo.PaymentWarningStatsVO;
import com.enterprise.exhibition.payment.vo.PaymentWarningVO;
import com.enterprise.exhibition.payment.vo.WarningTrendVO;
import com.enterprise.exhibition.participation.entity.Participation;
import com.enterprise.exhibition.participation.mapper.ParticipationMapper;
import com.enterprise.exhibition.system.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final PaymentMapper paymentMapper;
    private final ExhibitionMapper exhibitionMapper;
    private final ParticipationMapper participationMapper;
    private final NotificationService notificationService;

    @Override
    public PageResult<PaymentVO> page(PaymentPageQueryDTO queryDTO) {
        long current = queryDTO.getCurrent() == null ? 1L : queryDTO.getCurrent();
        long size = queryDTO.getSize() == null ? 10L : queryDTO.getSize();

        Page<Payment> page = new Page<>(current, size);
        LambdaQueryWrapper<Payment> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.like(StringUtils.hasText(queryDTO.getEnterpriseName()), Payment::getEnterpriseName, queryDTO.getEnterpriseName());

        // 根据收款完成状态过滤 (SQL 级别，确保分页计数准确)
        if (StringUtils.hasText(queryDTO.getPaymentStatus())) {
            if ("pending".equals(queryDTO.getPaymentStatus())) {
                // 待收款：已收金额 < 应收金额
                queryWrapper.apply("received_amount < receivable_amount");
            } else if ("completed".equals(queryDTO.getPaymentStatus())) {
                // 已完成：已收金额 >= 应收金额
                queryWrapper.apply("received_amount >= receivable_amount");
            }
        }

        queryWrapper.orderByDesc(Payment::getCreatedTime);

        Page<Payment> resultPage = paymentMapper.selectPage(page, queryWrapper);
        List<PaymentVO> records = resultPage.getRecords().stream()
                .map(this::toVO)
                .toList();
        
        return new PageResult<>(records, resultPage.getTotal(), current, size);
    }
    
    /**
     * 根据收款完成状态过滤
     * @param vo 收款VO
     * @param paymentStatus 筛选状态：pending(待收款)、completed(已完成)、null(全部)
     * @return 是否符合筛选条件
     */
    private boolean filterByPaymentStatus(PaymentVO vo, String paymentStatus) {
        if (!StringUtils.hasText(paymentStatus)) {
            return true; // 不筛选，返回全部
        }
        
        double receivableAmount = parseAmount(vo.getReceivableAmount());
        double receivedAmount = parseAmount(vo.getReceivedAmount());
        
        boolean isCompleted = receivedAmount >= receivableAmount;
        
        return switch (paymentStatus) {
            case "pending" -> !isCompleted; // 待收款：已收 < 应收
            case "completed" -> isCompleted; // 已完成：已收 >= 应收
            default -> true; // 其他情况返回全部
        };
    }
    
    /**
     * 解析金额字符串为数值
     */
    private double parseAmount(String amountStr) {
        if (!StringUtils.hasText(amountStr)) {
            return 0.0;
        }
        try {
            // 移除可能的单位符号和格式字符
            String cleanAmount = amountStr.replaceAll("[^0-9.]", "");
            if (!StringUtils.hasText(cleanAmount)) {
                return 0.0;
            }
            return Double.parseDouble(cleanAmount);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    @Override
    public PaymentVO detail(Long id) {
        Payment payment = paymentMapper.selectById(id);
        if (payment == null) {
            throw new BusinessException("收款记录不存在");
        }
        return toVO(payment);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(PaymentSaveDTO saveDTO) {
        validateStatus(saveDTO.getPaymentStatus());
        validateAmounts(saveDTO.getReceivableAmount(), saveDTO.getReceivedAmount());

        Payment payment = new Payment();
        payment.setEnterpriseName(saveDTO.getEnterpriseName());
        payment.setExhibitionName(saveDTO.getExhibitionName());
        payment.setReceivableAmount(saveDTO.getReceivableAmount());
        payment.setReceivedAmount(saveDTO.getReceivedAmount());
        payment.setCompletionRate(calculateCompletionRate(saveDTO.getReceivableAmount(), saveDTO.getReceivedAmount()));
        payment.setPaymentStatus(saveDTO.getPaymentStatus());
        payment.setRemark(saveDTO.getRemark());
        paymentMapper.insert(payment);
        return payment.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PaymentUpdateDTO updateDTO) {
        Payment payment = paymentMapper.selectById(updateDTO.getId());
        if (payment == null) {
            throw new BusinessException("收款记录不存在");
        }

        validateStatus(updateDTO.getPaymentStatus());
        validateAmounts(updateDTO.getReceivableAmount(), updateDTO.getReceivedAmount());

        payment.setEnterpriseName(updateDTO.getEnterpriseName());
        payment.setExhibitionName(updateDTO.getExhibitionName());
        payment.setReceivableAmount(updateDTO.getReceivableAmount());
        payment.setReceivedAmount(updateDTO.getReceivedAmount());
        payment.setCompletionRate(calculateCompletionRate(updateDTO.getReceivableAmount(), updateDTO.getReceivedAmount()));
        payment.setPaymentStatus(updateDTO.getPaymentStatus());
        payment.setRemark(updateDTO.getRemark());
        paymentMapper.updateById(payment);

        // 如果收款已完成，自动处理相关的待办项
        if (updateDTO.getReceivedAmount().compareTo(updateDTO.getReceivableAmount()) >= 0) {
            notificationService.markAsProcessed("PAYMENT", payment.getId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (paymentMapper.selectById(id) == null) {
            throw new BusinessException("收款记录不存在");
        }
        paymentMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, PaymentStatusDTO statusDTO) {
        Payment payment = paymentMapper.selectById(id);
        if (payment == null) {
            throw new BusinessException("收款记录不存在");
        }

        validateStatus(statusDTO.getPaymentStatus());
        String newStatus = statusDTO.getPaymentStatus();
        payment.setPaymentStatus(newStatus);

        // 收款状态联动：根据状态自动调整已收金额和完成率，避免管理员漏改导致数据不一致
        java.math.BigDecimal receivable = payment.getReceivableAmount() != null
                ? payment.getReceivableAmount() : java.math.BigDecimal.ZERO;
        switch (newStatus) {
            case "PENDING":
                // 待收款：清零已收
                payment.setReceivedAmount(java.math.BigDecimal.ZERO);
                payment.setCompletionRate(0);
                break;
            case "DEPOSIT_RECEIVED":
                // 定金已收：已收 = 应收 × 40%
                payment.setReceivedAmount(receivable
                        .multiply(new java.math.BigDecimal("0.4"))
                        .setScale(2, java.math.RoundingMode.HALF_UP));
                payment.setCompletionRate(40);
                break;
            case "BALANCE_PENDING":
                // 尾款待收：保持当前已收金额，仅修正完成率（避免与已收/应收脱节）
                payment.setCompletionRate(calculateCompletionRate(receivable, payment.getReceivedAmount()));
                break;
            case "COMPLETED":
                // 已完成：已收 = 应收
                payment.setReceivedAmount(receivable);
                payment.setCompletionRate(100);
                break;
            default:
                // 未知状态不联动
                break;
        }

        paymentMapper.updateById(payment);

        // 同步更新参展记录中的收款状态
        syncParticipationPaymentStatus(payment.getEnterpriseName(),
                payment.getExhibitionName(), statusDTO.getPaymentStatus());

        // 如果状态变更为 COMPLETED (已完成)，标记待办已处理
        if ("COMPLETED".equals(statusDTO.getPaymentStatus())) {
            notificationService.markAsProcessed("PAYMENT", payment.getId());
        }
    }

    /**
     * 同步参展记录中的收款状态
     * 收款完成后自动更新 participation 表对应记录
     */
    private void syncParticipationPaymentStatus(String enterpriseName, String exhibitionName, String newStatus) {
        if (!StringUtils.hasText(enterpriseName) || !StringUtils.hasText(exhibitionName)) return;
        Participation p = participationMapper.selectOne(
            new LambdaQueryWrapper<Participation>()
                .eq(Participation::getEnterpriseName, enterpriseName)
                .eq(Participation::getExhibitionName, exhibitionName)
        );
        if (p != null) {
            p.setPaymentStatus(newStatus);
            participationMapper.updateById(p);
        }
    }

    private PaymentVO toVO(Payment payment) {
        PaymentVO vo = new PaymentVO();
        vo.setId(payment.getId());
        vo.setEnterpriseName(payment.getEnterpriseName());
        vo.setExhibitionName(payment.getExhibitionName());
        vo.setReceivableAmount(formatAmount(payment.getReceivableAmount()));
        vo.setReceivedAmount(formatAmount(payment.getReceivedAmount()));
        vo.setCompletionRate(payment.getCompletionRate());
        vo.setPaymentStatus(payment.getPaymentStatus());
        vo.setPaymentStatusText(resolveStatusText(payment.getPaymentStatus()));
        vo.setRemark(payment.getRemark());
        vo.setCreatedTime(payment.getCreatedTime());
        vo.setUpdatedTime(payment.getUpdatedTime());
        return vo;
    }

    private String resolveStatusText(String status) {
        if (!StringUtils.hasText(status)) {
            return "";
        }
        return PaymentStatusEnum.resolveText(status);
    }

    private void validateStatus(String status) {
        if (!StringUtils.hasText(status) || !PaymentStatusEnum.contains(status)) {
            throw new BusinessException("收款状态不合法");
        }
    }

    private void validateAmounts(BigDecimal receivableAmount, BigDecimal receivedAmount) {
        if (receivableAmount == null || receivableAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("应收金额必须大于0");
        }
        if (receivedAmount == null || receivedAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("已收金额不能小于0");
        }
        if (receivedAmount.compareTo(receivableAmount) > 0) {
            throw new BusinessException("已收金额不能大于应收金额");
        }
    }

    private Integer calculateCompletionRate(BigDecimal receivableAmount, BigDecimal receivedAmount) {
        if (receivableAmount == null || receivedAmount == null || receivableAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        int completionRate = receivedAmount.multiply(BigDecimal.valueOf(100))
                .divide(receivableAmount, 0, RoundingMode.HALF_UP)
                .intValue();
        return Math.max(0, Math.min(completionRate, 100));
    }

    private String formatAmount(BigDecimal amount) {
        if (amount == null) {
            return "¥0.00";
        }
        return "¥" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * 获取收款预警统计信息
     */
    @Override
    public PaymentWarningStatsVO getWarningStats() {
        List<PaymentWarningVO> allWarnings = getWarningList();
        
        PaymentWarningStatsVO stats = new PaymentWarningStatsVO();
        
        // 统计各风险级别数量
        int highCount = 0;
        int mediumCount = 0;
        int lowCount = 0;
        BigDecimal totalPending = BigDecimal.ZERO;
        BigDecimal highRiskPending = BigDecimal.ZERO;
        
        for (PaymentWarningVO warning : allWarnings) {
            BigDecimal pending = warning.getPendingAmount();
            if (pending != null) {
                totalPending = totalPending.add(pending);
            }
            
            switch (warning.getWarningLevel()) {
                case "HIGH":
                    highCount++;
                    if (pending != null) {
                        highRiskPending = highRiskPending.add(pending);
                    }
                    break;
                case "MEDIUM":
                    mediumCount++;
                    break;
                case "LOW":
                    lowCount++;
                    break;
            }
        }
        
        stats.setHighRiskCount(highCount);
        stats.setMediumRiskCount(mediumCount);
        stats.setLowRiskCount(lowCount);
        stats.setTotalPendingAmount(totalPending);
        stats.setHighRiskPendingAmount(highRiskPending);
        
        // 获取前5条预警，按风险级别优先排序（高 > 中 > 低）
        List<PaymentWarningVO> topWarnings = allWarnings.stream()
                .sorted((a, b) -> {
                    int levelCompare = getRiskLevelOrder(a.getWarningLevel()) - getRiskLevelOrder(b.getWarningLevel());
                    if (levelCompare != 0) {
                        return levelCompare;
                    }
                    return b.getPendingAmount().compareTo(a.getPendingAmount());
                })
                .limit(5)
                .collect(Collectors.toList());
        
        stats.setTopWarnings(topWarnings);
        return stats;
    }

    /**
     * 获取所有预警列表
     */
    @Override
    public List<PaymentWarningVO> getWarningList() {
        // 查询所有未完成的收款记录
        LambdaQueryWrapper<Payment> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.ne(Payment::getPaymentStatus, "COMPLETED")
                .orderByDesc(Payment::getCreatedTime);
        
        List<Payment> payments = paymentMapper.selectList(queryWrapper);
        List<PaymentWarningVO> warnings = new ArrayList<>();
        
        for (Payment payment : payments) {
            PaymentWarningVO warning = analyzePaymentRisk(payment);
            if (warning != null) {
                warnings.add(warning);
            }
        }
        
        // 按风险级别和待收金额排序
        warnings.sort((a, b) -> {
            int levelCompare = getRiskLevelOrder(a.getWarningLevel()) - getRiskLevelOrder(b.getWarningLevel());
            if (levelCompare != 0) {
                return levelCompare;
            }
            return b.getPendingAmount().compareTo(a.getPendingAmount());
        });
        
        return warnings;
    }

    /**
     * 生成催款话术
     */
    @Override
    public String generateCollectionScript(Long id) {
        Payment payment = paymentMapper.selectById(id);
        if (payment == null) {
            throw new BusinessException("收款记录不存在");
        }
        
        BigDecimal pendingAmount = payment.getReceivableAmount().subtract(payment.getReceivedAmount());
        String status = payment.getPaymentStatus();
        int delayDays = calculateDelayDays(payment.getCreatedTime());
        
        StringBuilder script = new StringBuilder();
        script.append("尊敬的").append(payment.getEnterpriseName()).append("负责人：\n\n");
        script.append("您好！感谢贵司对").append(payment.getExhibitionName()).append("的支持与参与。\n\n");
        
        if ("DEPOSIT_RECEIVED".equals(status)) {
            // 定金已收，催尾款
            script.append("根据我们的记录，贵司已支付定金，目前尾款");
            script.append(formatAmount(pendingAmount));
            script.append("尚未到账。\n\n");
            
            if (delayDays > 30) {
                script.append("距离展会日期临近，为确保贵司展位顺利安排，恳请尽快安排尾款支付。\n\n");
            } else if (delayDays > 15) {
                script.append("为保障展会筹备工作顺利进行，烦请在近期安排尾款支付。\n\n");
            } else {
                script.append("烦请在方便时安排尾款支付，如有任何疑问请随时联系我们。\n\n");
            }
        } else if ("BALANCE_PENDING".equals(status)) {
            // 尾款待收
            script.append("根据我们的记录，贵司本次参展费用");
            script.append(formatAmount(pendingAmount));
            script.append("尚未到账。\n\n");
            
            if (delayDays > 30) {
                script.append("该款项已逾期较长时间，为避免影响贵司后续合作，恳请尽快安排支付。\n\n");
            } else if (delayDays > 15) {
                script.append("烦请尽快安排款项支付，以便我们为贵司提供更好的服务。\n\n");
            } else {
                script.append("烦请在方便时安排款项支付，感谢您的配合。\n\n");
            }
        } else {
            script.append("根据我们的记录，贵司本次参展相关款项");
            script.append(formatAmount(pendingAmount));
            script.append("尚待确认，烦请核实并安排支付。\n\n");
        }
        
        script.append("如已安排付款，请忽略此信息。如有任何问题，欢迎随时与我们联系。\n\n");
        script.append("祝商祺！");
        
        return script.toString();
    }

    /**
     * 分析收款风险
     */
    private PaymentWarningVO analyzePaymentRisk(Payment payment) {
        BigDecimal receivable = payment.getReceivableAmount();
        BigDecimal received = payment.getReceivedAmount();
        
        if (receivable == null || received == null) {
            return null;
        }
        
        BigDecimal pending = receivable.subtract(received);
        
        // 如果待收金额为0或负数，不需要预警
        if (pending.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        
        PaymentWarningVO warning = new PaymentWarningVO();
        warning.setId(payment.getId());
        warning.setEnterpriseName(payment.getEnterpriseName());
        warning.setExhibitionName(payment.getExhibitionName());
        warning.setReceivableAmount(receivable);
        warning.setReceivedAmount(received);
        warning.setPendingAmount(pending);
        warning.setCompletionRate(payment.getCompletionRate());
        warning.setPaymentStatus(payment.getPaymentStatus());
        
        // 获取关联的展会信息，拿到开始时间
        Exhibition exhibition = exhibitionMapper.selectOne(new LambdaQueryWrapper<Exhibition>()
                .eq(Exhibition::getName, payment.getExhibitionName()));

        LocalDateTime now = LocalDateTime.now();
        
        // 判断风险级别
        String warningLevel = "LOW";
        String warningReason = "收款进行中，建议定期跟进";
        String script = generateShortScript(payment, pending, 0); // 默认脚本

        if (exhibition != null && exhibition.getStartTime() != null) {
            long daysToStart = ChronoUnit.DAYS.between(now, exhibition.getStartTime());
            
            if (daysToStart <= 3) {
                warningLevel = "HIGH";
                warningReason = "展会即将在 " + (daysToStart < 0 ? 0 : daysToStart) + " 天后开始，款项尚未收齐，极高风险！";
                script = "【紧急催款】您好，" + payment.getExhibitionName() + " 还有 " + (daysToStart < 0 ? 0 : daysToStart) + " 天就要开始了，您的展位费还差 " + formatAmount(pending) + "，请务必在今日内完成支付，以免影响参展。";
            } else if (daysToStart <= 10) {
                warningLevel = "MEDIUM";
                warningReason = "展会临近（剩余 " + daysToStart + " 天），展前必须结清所有款项。";
                script = "【展前催款】您好，展会临近，请确认贵司的余款进度，以便我们为您办理后续的证件发放事宜。";
            } else {
                warningLevel = "LOW";
                warningReason = "距离展会开始还有 " + daysToStart + " 天，处于正常收款跟进期。";
                script = "【日常跟进】您好，" + payment.getExhibitionName() + " 正在筹备中，请按合同约定时间进行款项支付。";
            }
        } else {
            // 如果没找到展会时间，使用原有的基于天数的简单逻辑
            int delayDays = calculateDelayDays(payment.getCreatedTime());
            if (delayDays > 30) {
                warningLevel = "HIGH";
                warningReason = "收款拖延超过30天，建议立即跟进催款";
            } else if (delayDays > 15) {
                warningLevel = "MEDIUM";
                warningReason = "收款拖延超过15天，建议适时跟进";
            }
            script = generateShortScript(payment, pending, delayDays);
        }
        
        warning.setWarningLevel(warningLevel);
        warning.setWarningReason(warningReason);
        warning.setSuggestedScript(script);
        
        return warning;
    }

    /**
     * 生成简短催款建议
     */
    private String generateShortScript(Payment payment, BigDecimal pending, int delayDays) {
        if (delayDays > 30) {
            return "建议电话联系" + payment.getEnterpriseName() + "，确认" + formatAmount(pending) + "尾款支付计划";
        } else if (delayDays > 15) {
            return "建议发送催款函至" + payment.getEnterpriseName() + "，提醒" + formatAmount(pending) + "待收款项";
        } else {
            return "建议微信/邮件提醒" + payment.getEnterpriseName() + "安排" + formatAmount(pending) + "款项支付";
        }
    }

    /**
     * 计算拖延天数
     */
    private int calculateDelayDays(LocalDateTime createdTime) {
        if (createdTime == null) {
            return 0;
        }
        return (int) ChronoUnit.DAYS.between(createdTime, LocalDateTime.now());
    }

    /**
     * 获取风险级别排序值（用于排序，数值越小优先级越高）
     */
    private int getRiskLevelOrder(String level) {
        return switch (level) {
            case "HIGH" -> 1;
            case "MEDIUM" -> 2;
            case "LOW" -> 3;
            default -> 4;
        };
    }

    @Override
    public List<PaymentExcelData> getExportData() {
        List<Payment> list = paymentMapper.selectList(
                new LambdaQueryWrapper<Payment>().orderByDesc(Payment::getCreatedTime)
        );
        return list.stream().map(p -> {
            PaymentExcelData data = new PaymentExcelData();
            data.setEnterpriseName(p.getEnterpriseName());
            data.setExhibitionName(p.getExhibitionName());
            data.setReceivableAmount(formatAmount(p.getReceivableAmount()));
            data.setReceivedAmount(formatAmount(p.getReceivedAmount()));
            data.setCompletionRate(p.getCompletionRate());
            data.setPaymentStatus(resolveStatusText(p.getPaymentStatus()));
            data.setRemark(p.getRemark());
            return data;
        }).toList();
    }

    /**
     * 获取预警趋势数据
     * 模拟近N天的预警数据变化趋势
     */
    @Override
    public List<WarningTrendVO> getWarningTrend(int days) {
        List<WarningTrendVO> trendList = new ArrayList<>();
        LocalDate today = LocalDate.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd");
        
        // 获取当前所有预警数据作为基准
        List<PaymentWarningVO> currentWarnings = getWarningList();
        int baseHigh = (int) currentWarnings.stream().filter(w -> "HIGH".equals(w.getWarningLevel())).count();
        int baseMedium = (int) currentWarnings.stream().filter(w -> "MEDIUM".equals(w.getWarningLevel())).count();
        int baseLow = (int) currentWarnings.stream().filter(w -> "LOW".equals(w.getWarningLevel())).count();
        BigDecimal basePending = currentWarnings.stream()
                .map(PaymentWarningVO::getPendingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        // 生成趋势数据（模拟历史数据，实际项目中应从数据库查询历史快照）
        for (int i = days - 1; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            WarningTrendVO trend = new WarningTrendVO();
            trend.setDate(date);
            trend.setDateStr(date.format(formatter));
            
            // 模拟历史数据波动（基于当前数据加减随机波动）
            // 实际项目中应该从预警历史表查询
            double factor = 1.0 + (i * 0.03); // 越早的数据略高，模拟改善趋势
            int high = Math.max(0, (int) (baseHigh * factor + (i % 3 - 1)));
            int medium = Math.max(0, (int) (baseMedium * factor + (i % 2)));
            int low = Math.max(0, (int) (baseLow * factor));
            
            trend.setHighRiskCount(high);
            trend.setMediumRiskCount(medium);
            trend.setLowRiskCount(low);
            trend.setTotalCount(high + medium + low);
            trend.setPendingAmount(basePending.multiply(BigDecimal.valueOf(factor)));
            
            trendList.add(trend);
        }
        
        return trendList;
    }

    @Override
    public PaymentVO findByEnterpriseAndExhibition(String enterpriseName, String exhibitionName) {
        LambdaQueryWrapper<Payment> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Payment::getEnterpriseName, enterpriseName)
                   .eq(Payment::getExhibitionName, exhibitionName);
        
        Payment payment = paymentMapper.selectOne(queryWrapper);
        if (payment == null) {
            return null;
        }
        
        PaymentVO vo = new PaymentVO();
        BeanUtils.copyProperties(payment, vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markCollectionAction(Long id) {
        Payment payment = paymentMapper.selectById(id);
        if (payment == null) {
            throw new BusinessException("收款记录不存在");
        }
        
        // 发送消息给财务：业务员已催款
        notificationService.createBizNotification(
            "MESSAGE",
            "催款反馈通知",
            String.format("业务员已对企业【%s】在【%s】的欠款项进行电话/邮件催促，请财务留意近期入账情况。", 
                payment.getEnterpriseName(), payment.getExhibitionName()),
            "PAYMENT",
            payment.getId()
        );
    }

    @Override
    public com.enterprise.exhibition.payment.vo.PaymentStatsVO getPaymentStats() {
        // 获取所有收款记录
        List<Payment> allPayments = paymentMapper.selectList(new LambdaQueryWrapper<>());
        
        long pendingCount = 0;
        long completedCount = 0;
        BigDecimal pendingAmountSum = BigDecimal.ZERO;
        BigDecimal completedAmountSum = BigDecimal.ZERO;
        
        for (Payment payment : allPayments) {
            BigDecimal receivableAmount = payment.getReceivableAmount() != null ? payment.getReceivableAmount() : BigDecimal.ZERO;
            BigDecimal receivedAmount = payment.getReceivedAmount() != null ? payment.getReceivedAmount() : BigDecimal.ZERO;
            
            if (receivedAmount.compareTo(receivableAmount) >= 0) {
                // 已完成收款
                completedCount++;
                completedAmountSum = completedAmountSum.add(receivableAmount);
            } else {
                // 待收款
                pendingCount++;
                pendingAmountSum = pendingAmountSum.add(receivableAmount);
            }
        }
        
        com.enterprise.exhibition.payment.vo.PaymentStatsVO stats = new com.enterprise.exhibition.payment.vo.PaymentStatsVO();
        stats.setPendingCount(pendingCount);
        stats.setPendingAmount(pendingAmountSum.toString());
        stats.setCompletedCount(completedCount);
        stats.setCompletedAmount(completedAmountSum.toString());
        stats.setTotalCount(pendingCount + completedCount);
        stats.setTotalAmount(pendingAmountSum.add(completedAmountSum).toString());
        
        return stats;
    }
}
