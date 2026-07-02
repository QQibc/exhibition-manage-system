package com.enterprise.exhibition.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.enterprise.exhibition.system.entity.Notification;
import java.util.List;
import java.util.Map;

/**
 * 系统通知待办 Service
 */
public interface NotificationService extends IService<Notification> {

    /**
     * 获取当前用户的通知列表（分类展示）
     */
    Map<String, List<Notification>> getListGroupByCategory(Long userId);

    /**
     * 标记为已读
     */
    void markAsRead(Long id);

    /**
     * 全部标记为已读
     */
    void markAllAsRead(Long userId, String category);

    /**
     * 创建业务通知/待办（默认发给管理员）
     */
    void createBizNotification(String category, String title, String content, String bizType, Long bizId);

    /**
     * 创建业务通知/待办（指定接收用户）
     */
    void createBizNotification(String category, String title, String content, String bizType, Long bizId, Long targetUserId);

    /**
     * 标记业务为已处理
     */
    void markAsProcessed(String bizType, Long bizId);

    /**
     * 统计当前用户各分类下的未读数量
     * @param userId 用户ID
     * @return 形如 { NOTICE: 1, MESSAGE: 2, TODO: 3, TOTAL: 6 } 的映射
     */
    Map<String, Long> countUnreadByCategory(Long userId);
}
