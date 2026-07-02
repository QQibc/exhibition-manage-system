package com.enterprise.exhibition.participation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.exhibition.common.enums.ParticipationStatusEnum;
import com.enterprise.exhibition.common.exception.BusinessException;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.participation.dto.ParticipationPageQueryDTO;
import com.enterprise.exhibition.participation.dto.ParticipationSaveDTO;
import com.enterprise.exhibition.participation.dto.ParticipationStatusDTO;
import com.enterprise.exhibition.participation.dto.ParticipationUpdateDTO;
import com.enterprise.exhibition.participation.entity.Participation;
import com.enterprise.exhibition.participation.mapper.ParticipationMapper;
import com.enterprise.exhibition.participation.excel.ParticipationExcelData;
import com.enterprise.exhibition.participation.service.ParticipationService;
import com.enterprise.exhibition.participation.vo.ParticipationVO;
import com.enterprise.exhibition.exhibition.entity.Exhibition;
import com.enterprise.exhibition.exhibition.mapper.ExhibitionMapper;
import com.enterprise.exhibition.payment.mapper.PaymentMapper;
import com.enterprise.exhibition.payment.service.PaymentService;
import com.enterprise.exhibition.payment.dto.PaymentSaveDTO;
import com.enterprise.exhibition.system.service.NotificationService;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ParticipationServiceImpl implements ParticipationService {

    private final ParticipationMapper participationMapper;
    private final ExhibitionMapper exhibitionMapper;
    private final PaymentMapper paymentMapper;
    private final PaymentService paymentService;
    private final NotificationService notificationService;

    @Override
    public PageResult<ParticipationVO> page(ParticipationPageQueryDTO queryDTO) {
        long current = queryDTO.getCurrent() == null ? 1L : queryDTO.getCurrent();
        long size = queryDTO.getSize() == null ? 10L : queryDTO.getSize();

        Page<Participation> page = new Page<>(current, size);
        LambdaQueryWrapper<Participation> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.like(StringUtils.hasText(queryDTO.getEnterpriseName()), Participation::getEnterpriseName, queryDTO.getEnterpriseName())
                .like(StringUtils.hasText(queryDTO.getExhibitionName()), Participation::getExhibitionName, queryDTO.getExhibitionName())
                .eq(StringUtils.hasText(queryDTO.getStatus()), Participation::getStatus, queryDTO.getStatus());

        // 根据展会类型筛选参展记录
        if (StringUtils.hasText(queryDTO.getExhibitionType())) {
            // 查询符合类型的展会名称列表
            LambdaQueryWrapper<Exhibition> exhibitionWrapper = new LambdaQueryWrapper<>();
            exhibitionWrapper.eq(Exhibition::getType, queryDTO.getExhibitionType());
            List<Exhibition> exhibitions = exhibitionMapper.selectList(exhibitionWrapper);
            Set<String> exhibitionNames = exhibitions.stream()
                    .map(Exhibition::getName)
                    .collect(Collectors.toSet());
            
            // 只查询这些展会的参展记录
            if (!exhibitionNames.isEmpty()) {
                queryWrapper.in(Participation::getExhibitionName, exhibitionNames);
            } else {
                // 如果没有符合条件的展会，返回空结果
                return new PageResult<>(List.of(), 0L, current, size);
            }
        }

        queryWrapper.orderByDesc(Participation::getCreatedTime);

        Page<Participation> resultPage = participationMapper.selectPage(page, queryWrapper);
        List<ParticipationVO> records = resultPage.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, resultPage.getTotal(), resultPage.getCurrent(), resultPage.getSize());
    }

    @Override
    public ParticipationVO detail(Long id) {
        Participation participation = participationMapper.selectById(id);
        if (participation == null) {
            throw new BusinessException("参展记录不存在");
        }
        return toVO(participation);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(ParticipationSaveDTO saveDTO) {
        validateStatus(saveDTO.getStatus());

        Participation participation = new Participation();
        participation.setEnterpriseName(saveDTO.getEnterpriseName());
        participation.setExhibitionName(saveDTO.getExhibitionName());
        participation.setBoothArea(saveDTO.getBoothArea());
        participation.setReceivedAmount(saveDTO.getReceivedAmount());
        // participation.setActualReceivedAmount(saveDTO.getActualReceivedAmount()); // 临时注释
        participation.setPaymentStatus(saveDTO.getPaymentStatus());
        participation.setStatus(saveDTO.getStatus());
        participation.setRemark(saveDTO.getRemark());
        participationMapper.insert(participation);

        // 自动创建对应的收款记录
        createPaymentRecord(saveDTO);
    }

    /**
     * 创建收款记录
     */
    private void createPaymentRecord(ParticipationSaveDTO saveDTO) {
        PaymentSaveDTO paymentSaveDTO = new PaymentSaveDTO();
        paymentSaveDTO.setEnterpriseName(saveDTO.getEnterpriseName());
        paymentSaveDTO.setExhibitionName(saveDTO.getExhibitionName());
        
        // 设置应收金额（使用展位费作为应收金额）
        if (saveDTO.getReceivedAmount() != null && !saveDTO.getReceivedAmount().isEmpty()) {
            try {
                // 解析展位费字符串，去除非数字字符
                String cleanAmount = saveDTO.getReceivedAmount().replaceAll("[^0-9.]", "");
                BigDecimal receivableAmount = new BigDecimal(cleanAmount);
                paymentSaveDTO.setReceivableAmount(receivableAmount);
            } catch (NumberFormatException e) {
                paymentSaveDTO.setReceivableAmount(BigDecimal.ZERO);
            }
        } else {
            paymentSaveDTO.setReceivableAmount(BigDecimal.ZERO);
        }
        
        // 设置已收金额（暂时设置为0，等已收金额字段启用后使用实际值）
        paymentSaveDTO.setReceivedAmount(BigDecimal.ZERO);
        
        // 根据收款状态设置收款状态
        String status = saveDTO.getPaymentStatus();
        if ("COMPLETED".equals(status) || "已完成".equals(status)) {
            paymentSaveDTO.setPaymentStatus("COMPLETED");
        } else if ("BALANCE_PENDING".equals(status) || "部分收款".equals(status) || "尾款待收".equals(status)) {
            paymentSaveDTO.setPaymentStatus("BALANCE_PENDING");
        } else {
            paymentSaveDTO.setPaymentStatus("DEPOSIT_RECEIVED");
        }
        
        paymentSaveDTO.setRemark("参展记录自动创建");
        
        try {
            Long paymentId = paymentService.save(paymentSaveDTO);
            System.out.println("收款记录创建成功，ID: " + paymentId);
            
            // 自动创建收款确认待办 (优化为高密度信息标题)
            notificationService.createBizNotification(
                "TODO",
                "待确认收款",
                String.format("【%s】%s - 应收：%s", 
                    saveDTO.getEnterpriseName(), 
                    saveDTO.getExhibitionName(),
                    saveDTO.getReceivedAmount() != null ? saveDTO.getReceivedAmount() : "待定"),
                "PAYMENT",
                paymentId
            );
            System.out.println("通知待办创建成功");
        } catch (Exception e) {
            System.err.println("自动同步收款/通知失败: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ParticipationUpdateDTO updateDTO) {
        Participation participation = participationMapper.selectById(updateDTO.getId());
        if (participation == null) {
            throw new BusinessException("参展记录不存在");
        }

        // 保存旧的关联信息，用于同步收款记录
        String oldEnterpriseName = participation.getEnterpriseName();
        String oldExhibitionName = participation.getExhibitionName();

        validateStatus(updateDTO.getStatus());

        participation.setEnterpriseName(updateDTO.getEnterpriseName());
        participation.setExhibitionName(updateDTO.getExhibitionName());
        participation.setBoothArea(updateDTO.getBoothArea());
        participation.setReceivedAmount(updateDTO.getReceivedAmount());
        participation.setPaymentStatus(updateDTO.getPaymentStatus());
        participation.setStatus(updateDTO.getStatus());
        participation.setRemark(updateDTO.getRemark());
        participationMapper.updateById(participation);

        // 同步更新对应的收款记录
        syncPaymentRecord(updateDTO, oldEnterpriseName, oldExhibitionName);
    }

    /**
     * 同步更新收款记录
     */
    private void syncPaymentRecord(ParticipationUpdateDTO updateDTO, String oldEnterpriseName, String oldExhibitionName) {
        // 查找对应的收款记录（使用旧的关联信息查找）
        com.enterprise.exhibition.payment.entity.Payment payment = paymentMapper.selectOne(new LambdaQueryWrapper<com.enterprise.exhibition.payment.entity.Payment>()
                .eq(com.enterprise.exhibition.payment.entity.Payment::getEnterpriseName, oldEnterpriseName)
                .eq(com.enterprise.exhibition.payment.entity.Payment::getExhibitionName, oldExhibitionName));

        if (payment != null) {
            // 同步基本信息（防止企业名/展会名变更导致断联）
            payment.setEnterpriseName(updateDTO.getEnterpriseName());
            payment.setExhibitionName(updateDTO.getExhibitionName());

            // 同步参展记录里的"已收金额"到收款记录的 receivedAmount
            // 修复点：原实现错把"已收金额"塞给了 receivableAmount，会破坏应收/已收语义
            if (updateDTO.getReceivedAmount() != null && !updateDTO.getReceivedAmount().isEmpty()) {
                try {
                    // 清洗金额字符串，仅保留数字与小数点
                    String cleanAmount = updateDTO.getReceivedAmount().replaceAll("[^0-9.]", "");
                    if (!cleanAmount.isEmpty()) {
                        java.math.BigDecimal newReceived = new java.math.BigDecimal(cleanAmount);
                        // 防御：已收不能超过应收（参展端编辑只允许补录已收，不能改应收）
                        java.math.BigDecimal receivable = payment.getReceivableAmount() != null
                                ? payment.getReceivableAmount() : java.math.BigDecimal.ZERO;
                        if (newReceived.compareTo(receivable) > 0) {
                            newReceived = receivable;
                        }
                        payment.setReceivedAmount(newReceived);

                        // 根据已收/应收重新计算完成率
                        if (receivable.compareTo(java.math.BigDecimal.ZERO) > 0) {
                            int completionRate = newReceived.multiply(java.math.BigDecimal.valueOf(100))
                                    .divide(receivable, 0, java.math.RoundingMode.HALF_UP)
                                    .intValue();
                            payment.setCompletionRate(Math.max(0, Math.min(completionRate, 100)));
                        }
                    }
                } catch (Exception e) {
                    // 金额解析失败时跳过同步，避免污染收款记录
                }
            }
            paymentMapper.updateById(payment);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Participation participation = participationMapper.selectById(id);
        if (participation == null) {
            throw new BusinessException("参展记录不存在");
        }
        participationMapper.deleteById(id);

        // 同步删除对应的收款记录
        deletePaymentRecord(participation);
    }

    /**
     * 同步删除收款记录
     */
    private void deletePaymentRecord(Participation participation) {
        paymentMapper.delete(new LambdaQueryWrapper<com.enterprise.exhibition.payment.entity.Payment>()
                .eq(com.enterprise.exhibition.payment.entity.Payment::getEnterpriseName, participation.getEnterpriseName())
                .eq(com.enterprise.exhibition.payment.entity.Payment::getExhibitionName, participation.getExhibitionName()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, ParticipationStatusDTO statusDTO) {
        Participation participation = participationMapper.selectById(id);
        if (participation == null) {
            throw new BusinessException("参展记录不存在");
        }

        validateStatus(statusDTO.getStatus());
        participation.setStatus(statusDTO.getStatus());
        participationMapper.updateById(participation);
    }

    private ParticipationVO toVO(Participation participation) {
        ParticipationVO vo = new ParticipationVO();
        vo.setId(participation.getId());
        vo.setEnterpriseName(participation.getEnterpriseName());
        vo.setExhibitionName(participation.getExhibitionName());
        vo.setBoothArea(participation.getBoothArea());
        vo.setReceivedAmount(participation.getReceivedAmount());
        vo.setPaymentStatus(participation.getPaymentStatus());
        vo.setStatus(participation.getStatus());
        vo.setStatusText(resolveStatusText(participation.getStatus()));
        vo.setRemark(participation.getRemark());
        vo.setCreatedTime(participation.getCreatedTime());
        vo.setUpdatedTime(participation.getUpdatedTime());

        // 通过展会名称查询展会时间
        if (StringUtils.hasText(participation.getExhibitionName())) {
            Exhibition exhibition = exhibitionMapper.selectOne(
                new LambdaQueryWrapper<Exhibition>()
                    .eq(Exhibition::getName, participation.getExhibitionName())
                    .last("LIMIT 1")
            );
            if (exhibition != null && exhibition.getStartTime() != null && exhibition.getEndTime() != null) {
                java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd");
                vo.setExhibitionTime(exhibition.getStartTime().format(fmt) + " ~ " + exhibition.getEndTime().format(fmt));
            }
        }

        return vo;
    }

    private String resolveStatusText(String status) {
        if (!StringUtils.hasText(status)) {
            return "";
        }
        return ParticipationStatusEnum.resolveText(status);
    }

    private void validateStatus(String status) {
        if (!StringUtils.hasText(status) || !ParticipationStatusEnum.contains(status)) {
            throw new BusinessException("参展状态不合法");
        }
    }

    @Override
    public List<ParticipationExcelData> getExportData() {
        List<Participation> list = participationMapper.selectList(
                new LambdaQueryWrapper<Participation>().orderByDesc(Participation::getCreatedTime)
        );
        return list.stream().map(p -> {
            ParticipationExcelData data = new ParticipationExcelData();
            data.setEnterpriseName(p.getEnterpriseName());
            data.setExhibitionName(p.getExhibitionName());
            data.setBoothArea(p.getBoothArea());
            data.setReceivedAmount(p.getReceivedAmount());
            data.setPaymentStatus(p.getPaymentStatus());
            data.setStatus(resolveStatusText(p.getStatus()));
            data.setRemark(p.getRemark());
            return data;
        }).toList();
    }
}
