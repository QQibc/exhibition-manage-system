package com.enterprise.exhibition.exhibition.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.enterprise.exhibition.exhibition.entity.Exhibition;
import com.enterprise.exhibition.exhibition.mapper.ExhibitionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 展会状态自动流转定时任务
 * 每小时执行一次：
 * 1. 筹备中(PREPARING) → 到达开始时间 → 进行中(IN_PROGRESS)
 * 2. 进行中(IN_PROGRESS) → 超过结束时间 → 已结束(FINISHED)
 * 3. 报名状态：到达截止日期 → OPEN 自动变 CLOSED
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExhibitionScheduler {

    private final ExhibitionMapper exhibitionMapper;

    /** 每小时执行一次展会状态自动流转 */
    @Scheduled(cron = "0 0 * * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void autoTransitionExhibitionStatus() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();

        // 筹备中 → 进行中（到达开始时间）
        List<Exhibition> preparing = exhibitionMapper.selectList(
            new LambdaQueryWrapper<Exhibition>()
                .eq(Exhibition::getStatus, "PREPARING")
                .le(Exhibition::getStartTime, now)
        );
        for (Exhibition e : preparing) {
            e.setStatus("IN_PROGRESS");
            exhibitionMapper.updateById(e);
            log.info("展会 [{}] 状态自动变更为 IN_PROGRESS", e.getName());
        }

        // 进行中 → 已结束（超过结束时间）
        List<Exhibition> inProgress = exhibitionMapper.selectList(
            new LambdaQueryWrapper<Exhibition>()
                .eq(Exhibition::getStatus, "IN_PROGRESS")
                .le(Exhibition::getEndTime, now)
        );
        for (Exhibition e : inProgress) {
            e.setStatus("FINISHED");
            exhibitionMapper.updateById(e);
            log.info("展会 [{}] 状态自动变更为 FINISHED", e.getName());
        }

        // 报名状态：到达截止日期 → OPEN 自动变 CLOSED
        List<Exhibition> openRegistration = exhibitionMapper.selectList(
            new LambdaQueryWrapper<Exhibition>()
                .eq(Exhibition::getRegistrationStatus, "OPEN")
                .le(Exhibition::getRegistrationDeadline, today)
        );
        for (Exhibition e : openRegistration) {
            e.setRegistrationStatus("CLOSED");
            exhibitionMapper.updateById(e);
            log.info("展会 [{}] 报名状态自动变更为 CLOSED", e.getName());
        }
    }
}
