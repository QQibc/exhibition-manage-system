package com.enterprise.exhibition.venue.controller;

import com.enterprise.exhibition.auth.entity.User;
import com.enterprise.exhibition.auth.mapper.UserMapper;
import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.common.util.ServletUtils;
import com.enterprise.exhibition.venue.dto.BoothReservationDTO;
import com.enterprise.exhibition.venue.entity.ExhibitionBooth;
import com.enterprise.exhibition.venue.service.ExhibitionBoothService;
import com.enterprise.exhibition.venue.vo.ReservationVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 展会展位控制器
 * 处理展位预约、审核等接口
 */
@RestController
@RequestMapping("/api/exhibition-booth")
public class ExhibitionBoothController {

    @Autowired
    private ExhibitionBoothService exhibitionBoothService;

    @Autowired
    private UserMapper userMapper;

    /**
     * 企业预约展位
     * @param dto 预约信息
     * @return 预约结果
     */
    @PostMapping("/reserve")
    public ApiResult<?> reserve(@RequestBody BoothReservationDTO dto) {
        try {
            // 获取当前登录用户
            String username = ServletUtils.getCurrentUsername();
            User user = userMapper.selectByUsername(username);
            if (user == null) {
                return ApiResult.fail("用户未登录");
            }

            // 检查是否是企业用户
            if (!"ENTERPRISE".equals(user.getRole())) {
                return ApiResult.fail("只有企业用户才能预约展位");
            }

            // 多展位优先：传入 boothIds 时走批量分支
            if (dto.getBoothIds() != null && !dto.getBoothIds().isEmpty()) {
                java.util.List<ExhibitionBooth> results = exhibitionBoothService.reserveBooths(dto, user.getId());
                return ApiResult.success(results);
            }

            // 单展位回退入口（兼容旧前端）
            ExhibitionBooth result = exhibitionBoothService.reserveBooth(dto, user.getId());
            return ApiResult.success(result);
        } catch (Exception e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 取消预约
     * @param id 展会展位ID
     * @return 操作结果
     */
    @PostMapping("/cancel/{id}")
    public ApiResult<Boolean> cancel(@PathVariable Long id) {
        try {
            String username = ServletUtils.getCurrentUsername();
            User user = userMapper.selectByUsername(username);
            if (user == null) {
                return ApiResult.fail("用户未登录");
            }

            boolean result = exhibitionBoothService.cancelReservation(id, user.getId());
            return ApiResult.success(result);
        } catch (Exception e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 审核通过预约（管理员）
     * @param id 展会展位ID
     * @return 操作结果
     */
    @PostMapping("/approve/{id}")
    public ApiResult<Boolean> approve(@PathVariable Long id) {
        try {
            boolean result = exhibitionBoothService.approveReservation(id);
            return ApiResult.success(result);
        } catch (Exception e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 拒绝预约（管理员）
     * @param id 展会展位ID
     * @param rejectReason 拒绝原因
     * @return 操作结果
     */
    @PostMapping("/reject/{id}")
    public ApiResult<Boolean> reject(@PathVariable Long id, @RequestParam String rejectReason) {
        try {
            boolean result = exhibitionBoothService.rejectReservation(id, rejectReason);
            return ApiResult.success(result);
        } catch (Exception e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 获取我的预约列表（企业用户）
     * @return 预约列表
     */
    @GetMapping("/my-reservations")
    public ApiResult<List<ReservationVO>> myReservations() {
        try {
            String username = ServletUtils.getCurrentUsername();
            User user = userMapper.selectByUsername(username);
            if (user == null) {
                return ApiResult.fail("用户未登录");
            }

            List<ReservationVO> list = exhibitionBoothService.listByEnterpriseUser(user.getId());
            return ApiResult.success(list);
        } catch (Exception e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 获取待审核的预约列表（管理员）
     * @return 待审核预约列表
     */
    @GetMapping("/pending")
    public ApiResult<List<ReservationVO>> pendingReservations() {
        List<ReservationVO> list = exhibitionBoothService.listPendingReservations();
        return ApiResult.success(list);
    }

    /**
     * 企业用户确认尾款支付
     * 将收款记录的已收金额补齐为应收金额，状态改为 COMPLETED
     */
    @PostMapping("/pay-balance/{id}")
    public ApiResult<Boolean> payBalance(@PathVariable Long id) {
        try {
            String username = ServletUtils.getCurrentUsername();
            User user = userMapper.selectByUsername(username);
            if (user == null) {
                return ApiResult.fail("用户未登录");
            }
            if (!"ENTERPRISE".equals(user.getRole())) {
                return ApiResult.fail("只有企业用户才能操作");
            }

            boolean result = exhibitionBoothService.payBalance(id, user.getId());
            return ApiResult.success(result);
        } catch (Exception e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 企业仪表盘统计数据
     * 返回：待审核数、已确认数、待付尾款数、已完成数
     */
    @GetMapping("/dashboard-stats")
    public ApiResult<Map<String, Object>> dashboardStats() {
        try {
            String username = ServletUtils.getCurrentUsername();
            User user = userMapper.selectByUsername(username);
            if (user == null) {
                return ApiResult.fail("用户未登录");
            }

            List<ReservationVO> all = exhibitionBoothService.listByEnterpriseUser(user.getId());

            // 各状态统计
            long reserved = all.stream().filter(r -> "RESERVED".equals(r.getStatus())).count();
            long sold = all.stream().filter(r -> "SOLD".equals(r.getStatus())).count();
            long rejected = all.stream().filter(r -> "REJECTED".equals(r.getStatus())).count();
            long cancelled = all.stream().filter(r -> "CANCELLED".equals(r.getStatus())).count();
            // 待付尾款：已确认但收款未完成
            long pendingBalance = all.stream()
                    .filter(r -> "SOLD".equals(r.getStatus()) && !"COMPLETED".equals(r.getPaymentStatus()))
                    .count();
            // 已付清
            long completed = all.stream()
                    .filter(r -> "SOLD".equals(r.getStatus()) && "COMPLETED".equals(r.getPaymentStatus()))
                    .count();

            Map<String, Object> stats = new HashMap<>();
            stats.put("total", all.size());
            stats.put("reserved", reserved);
            stats.put("sold", sold);
            stats.put("rejected", rejected);
            stats.put("cancelled", cancelled);
            stats.put("pendingBalance", pendingBalance);
            stats.put("completed", completed);

            return ApiResult.success(stats);
        } catch (Exception e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 初始化展会展位（管理员，当展会关联场馆时调用）
     * @param exhibitionId 展会ID
     * @param venueId 场馆ID
     * @return 操作结果
     */
    @PostMapping("/init/{exhibitionId}/{venueId}")
    public ApiResult<Boolean> initBooths(@PathVariable Long exhibitionId, @PathVariable Long venueId) {
        try {
            exhibitionBoothService.initExhibitionBooths(exhibitionId, venueId);
            return ApiResult.success(true);
        } catch (Exception e) {
            return ApiResult.fail(e.getMessage());
        }
    }
}
