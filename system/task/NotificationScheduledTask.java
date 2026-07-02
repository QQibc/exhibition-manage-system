package com.enterprise.exhibition.system.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.enterprise.exhibition.companion.mapper.CompanionMapper;
import com.enterprise.exhibition.companion.entity.Companion;
import com.enterprise.exhibition.exhibition.entity.Exhibition;
import com.enterprise.exhibition.exhibition.mapper.ExhibitionMapper;
import com.enterprise.exhibition.participation.entity.Participation;
import com.enterprise.exhibition.participation.mapper.ParticipationMapper;
import com.enterprise.exhibition.payment.entity.Payment;
import com.enterprise.exhibition.payment.mapper.PaymentMapper;
import com.enterprise.exhibition.system.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 系统自动化通知定时任务
 * 实现业务驱动的智能提醒逻辑
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class NotificationScheduledTask {

    private final ExhibitionMapper exhibitionMapper;
    private final PaymentMapper paymentMapper;
    private final ParticipationMapper participationMapper;
    private final CompanionMapper companionMapper;
    private final NotificationService notificationService;

    /**
     * 每天凌晨 1 点执行
     * 扫描业务风险并生成提醒
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void execute() {
        log.info("开始执行自动化业务通知扫描任务...");
        scanExhibitionPreparation();
        scanPaymentRisk();
        scanInternationalPersonnel();
        log.info("自动化业务通知扫描任务完成。");
    }

    /**
     * 1. 扫描展会筹备任务 (开始前 7 天)
     */
    private void scanExhibitionPreparation() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime targetDate = now.plusDays(7);
        
        List<Exhibition> list = exhibitionMapper.selectList(new LambdaQueryWrapper<Exhibition>()
                .eq(Exhibition::getStatus, "PREPARING"));

        for (Exhibition exhibition : list) {
            if (exhibition.getStartTime() != null) {
                long days = ChronoUnit.DAYS.between(now.toLocalDate(), exhibition.getStartTime().toLocalDate());
                if (days == 7) {
                    notificationService.createBizNotification(
                        "TODO",
                        "展会筹备检查",
                        String.format("【筹备提醒】%s 还有 7 天开始，请检查目标面积及招展情况。", exhibition.getName()),
                        "EXHIBITION",
                        exhibition.getId()
                    );
                }
            }
        }
    }

    /**
     * 2. 扫描收款风险消息 (开始前 5 天，且欠款 > 50%)
     */
    private void scanPaymentRisk() {
        LocalDateTime now = LocalDateTime.now();
        List<Payment> payments = paymentMapper.selectList(new LambdaQueryWrapper<Payment>()
                .ne(Payment::getPaymentStatus, "COMPLETED"));

        for (Payment payment : payments) {
            Exhibition exhibition = exhibitionMapper.selectOne(new LambdaQueryWrapper<Exhibition>()
                    .eq(Exhibition::getName, payment.getExhibitionName()));
            
            if (exhibition != null && exhibition.getStartTime() != null) {
                long days = ChronoUnit.DAYS.between(now.toLocalDate(), exhibition.getStartTime().toLocalDate());
                // 风险预警：展前 5 天
                if (days <= 5 && days >= 0) {
                    BigDecimal receivable = payment.getReceivableAmount();
                    BigDecimal received = payment.getReceivedAmount();
                    if (receivable != null && received != null && receivable.compareTo(BigDecimal.ZERO) > 0) {
                        // 欠款 > 50%
                        if (received.divide(receivable, 2, RoundingMode.HALF_UP).compareTo(new BigDecimal("0.5")) < 0) {
                            notificationService.createBizNotification(
                                "MESSAGE",
                                "高风险收款预警",
                                String.format("【催款预警】%s - 欠款：¥%s（仅完成%d%%），展会%d天后开始", 
                                    payment.getEnterpriseName(), 
                                    receivable.subtract(received).toString(),
                                    received.multiply(new BigDecimal("100")).divide(receivable, 0, RoundingMode.HALF_UP).intValue(),
                                    days),
                                "PAYMENT",
                                payment.getId()
                            );
                        }
                    }
                }
            }
        }
    }

    /**
     * 3. 扫描国际展会随行人员补全 (参展后 3 天未录入)
     */
    private void scanInternationalPersonnel() {
        LocalDateTime now = LocalDateTime.now();
        // 查询所有 3 天前创建的参展记录
        List<Participation> list = participationMapper.selectList(new LambdaQueryWrapper<Participation>()
                .le(Participation::getCreatedTime, now.minusDays(3)));

        for (Participation participation : list) {
            // 检查展会类型是否为国际
            Exhibition exhibition = exhibitionMapper.selectOne(new LambdaQueryWrapper<Exhibition>()
                    .eq(Exhibition::getName, participation.getExhibitionName())
                    // 修复：数据库中 Exhibition.type 实际值为「国外展会」，原写「国际展会」导致永远扫不到
                    .eq(Exhibition::getType, "国外展会"));

            if (exhibition != null) {
                // 检查是否已录入随行人员 (通过企业名和展会名匹配)
                Long companionCount = companionMapper.selectCount(new LambdaQueryWrapper<Companion>()
                        .eq(Companion::getEnterpriseName, participation.getEnterpriseName())
                        .eq(Companion::getExhibitionName, participation.getExhibitionName()));
                
                if (companionCount == 0) {
                    notificationService.createBizNotification(
                        "TODO",
                        "录入随行人员",
                        String.format("【资料缺失】%s - 国际展会随行人员信息未补全", participation.getEnterpriseName()),
                        "PARTICIPATION",
                        participation.getId()
                    );
                }
            }
        }
    }
}
