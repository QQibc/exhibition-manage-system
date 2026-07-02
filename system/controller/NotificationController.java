package com.enterprise.exhibition.system.controller;

import com.enterprise.exhibition.auth.entity.User;
import com.enterprise.exhibition.auth.mapper.UserMapper;
import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.common.util.ServletUtils;
import com.enterprise.exhibition.system.entity.Notification;
import com.enterprise.exhibition.system.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 系统通知待办 Controller
 * 通知按用户维度隔离：管理员只看自己的，企业用户只看自己的
 */
@RestController
@RequestMapping("/api/system/notification")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserMapper userMapper;

    /**
     * 获取当前登录用户的通知列表（按分类分组）
     */
    @GetMapping("/list")
    public ApiResult<Map<String, List<Notification>>> getList() {
        // 取当前登录用户 id，避免企业用户拿不到自己的通知
        Long userId = currentUserId();
        if (userId == null) {
            return ApiResult.success(Map.of(
                    "NOTICE", Collections.emptyList(),
                    "MESSAGE", Collections.emptyList(),
                    "TODO", Collections.emptyList()
            ));
        }
        return ApiResult.success(notificationService.getListGroupByCategory(userId));
    }

    /**
     * 标记为已读
     */
    @PutMapping("/{id}/read")
    public ApiResult<Void> markAsRead(@PathVariable Long id) {
        notificationService.markAsRead(id);
        return ApiResult.success(null);
    }

    /**
     * 按分类全部标记当前登录用户的通知为已读
     */
    @PutMapping("/read-all/{category}")
    public ApiResult<Void> markAllAsRead(@PathVariable String category) {
        Long userId = currentUserId();
        if (userId != null) {
            notificationService.markAllAsRead(userId, category);
        }
        return ApiResult.success(null);
    }

    /**
     * 获取当前用户各分类下的未读数量
     * 前端铃铛红点直接读这个，避免拉全量列表再前端过滤
     */
    @GetMapping("/unread-count")
    public ApiResult<Map<String, Long>> unreadCount() {
        Long userId = currentUserId();
        if (userId == null) {
            return ApiResult.success(Map.of("NOTICE", 0L, "MESSAGE", 0L, "TODO", 0L, "TOTAL", 0L));
        }
        return ApiResult.success(notificationService.countUnreadByCategory(userId));
    }

    /**
     * 从拦截器存入的 username 中解析当前用户 id
     */
    private Long currentUserId() {
        String username = ServletUtils.getCurrentUsername();
        if (username == null) {
            return null;
        }
        User user = userMapper.selectByUsername(username);
        return user != null ? user.getId() : null;
    }
}
