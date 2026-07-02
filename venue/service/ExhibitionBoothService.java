package com.enterprise.exhibition.venue.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.enterprise.exhibition.venue.dto.BoothReservationDTO;
import com.enterprise.exhibition.venue.entity.ExhibitionBooth;
import com.enterprise.exhibition.venue.vo.ReservationVO;

import java.util.List;

/**
 * 展会展位服务接口
 * 处理展位预约、审核等业务
 */
public interface ExhibitionBoothService extends IService<ExhibitionBooth> {

    /**
     * 企业预约展位
     * @param dto 预约信息
     * @param userId 当前用户ID
     * @return 预约结果
     */
    ExhibitionBooth reserveBooth(BoothReservationDTO dto, Long userId);

    /**
     * 批量预约多个展位，全部成功才提交事务
     * @param dto 预约信息（boothIds 必填）
     * @param userId 当前用户ID
     * @return 创建/更新的预约记录列表
     */
    java.util.List<ExhibitionBooth> reserveBooths(BoothReservationDTO dto, Long userId);

    /**
     * 取消预约
     * @param exhibitionBoothId 展会展位ID
     * @param userId 当前用户ID
     * @return 是否成功
     */
    boolean cancelReservation(Long exhibitionBoothId, Long userId);

    /**
     * 审核通过预约
     * @param exhibitionBoothId 展会展位ID
     * @return 是否成功
     */
    boolean approveReservation(Long exhibitionBoothId);

    /**
     * 拒绝预约
     * @param exhibitionBoothId 展会展位ID
     * @param rejectReason 拒绝原因
     * @return 是否成功
     */
    boolean rejectReservation(Long exhibitionBoothId, String rejectReason);

    /**
     * 获取企业的预约列表
     * @param userId 企业用户ID
     * @return 预约列表
     */
    List<ReservationVO> listByEnterpriseUser(Long userId);

    /**
     * 获取待审核的预约列表（管理员用）
     * @return 待审核预约列表
     */
    List<ReservationVO> listPendingReservations();

    /**
     * 初始化展会的展位状态
     * 当展会关联场馆后，自动为该展会创建所有展位的初始状态
     * @param exhibitionId 展会ID
     * @param venueId 场馆ID
     */
    void initExhibitionBooths(Long exhibitionId, Long venueId);

    /**
     * 企业用户支付尾款
     * @param exhibitionBoothId 展会展位ID
     * @param userId 企业用户ID
     * @return 是否成功
     */
    boolean payBalance(Long exhibitionBoothId, Long userId);
}
