package com.enterprise.exhibition.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.enterprise.exhibition.system.entity.Notification;
import com.enterprise.exhibition.system.mapper.NotificationMapper;
import com.enterprise.exhibition.system.service.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * 系统通知待办 Service 实现
 */
@Service
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification> implements NotificationService {

    @Override
    public Map<String, List<Notification>> getListGroupByCategory(Long userId) {
        // 获取该用户所有未处理或未读的通知
        List<Notification> all = this.list(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .ne(Notification::getStatus, "PROCESSED")
                .orderByDesc(Notification::getCreateTime));

        // 按分类分组
        Map<String, List<Notification>> result = new HashMap<>();
        result.put("NOTICE", all.stream().filter(n -> "NOTICE".equals(n.getCategory())).collect(Collectors.toList()));
        result.put("MESSAGE", all.stream().filter(n -> "MESSAGE".equals(n.getCategory())).collect(Collectors.toList()));
        result.put("TODO", all.stream().filter(n -> "TODO".equals(n.getCategory())).collect(Collectors.toList()));
        
        return result;
    }

    @Override
    @Transactional
    public void markAsRead(Long id) {
        Notification notification = this.getById(id);
        if (notification != null) {
            notification.setStatus("READ");
            this.updateById(notification);
        }
    }

    @Override
    @Transactional
    public void markAllAsRead(Long userId, String category) {
        Notification update = new Notification();
        update.setStatus("READ");
        
        this.update(update, new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getCategory, category)
                .eq(Notification::getStatus, "UNREAD"));
    }

    @Override
    @Transactional
    public void createBizNotification(String category, String title, String content, String bizType, Long bizId) {
        // 默认发给管理员
        createBizNotification(category, title, content, bizType, bizId, 1L);
    }

    @Override
    @Transactional
    public void createBizNotification(String category, String title, String content, String bizType, Long bizId, Long targetUserId) {
        // 24h 内同 userId + category + bizType + bizId 去重
        // 避免重复操作/定时扫描导致通知堆积
        LocalDateTime now = LocalDateTime.now();
        Notification exist = this.getOne(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, targetUserId)
                .eq(Notification::getCategory, category)
                .eq(Notification::getBizType, bizType)
                .eq(Notification::getBizId, bizId)
                .ge(Notification::getCreateTime, now.minusHours(24))
                .ne(Notification::getStatus, "PROCESSED")
                .last("LIMIT 1"));
        if (exist != null) {
            return;
        }

        Notification notification = new Notification();
        notification.setUserId(targetUserId);
        notification.setCategory(category);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setBizType(bizType);
        notification.setBizId(bizId);
        notification.setStatus("UNREAD");
        this.save(notification);
    }

    @Override
    public Map<String, Long> countUnreadByCategory(Long userId) {
        // 一次查出该用户所有未读通知
        List<Notification> unread = this.list(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getStatus, "UNREAD"));

        long notice = unread.stream().filter(n -> "NOTICE".equals(n.getCategory())).count();
        long messageCount = unread.stream().filter(n -> "MESSAGE".equals(n.getCategory())).count();
        long todo = unread.stream().filter(n -> "TODO".equals(n.getCategory())).count();

        // 用 HashMap 而非 Map.of()，便于后续扩展分类
        Map<String, Long> result = new HashMap<>();
        result.put("NOTICE", notice);
        result.put("MESSAGE", messageCount);
        result.put("TODO", todo);
        result.put("TOTAL", (long) unread.size());
        return result;
    }

    @Override
    @Transactional
    public void markAsProcessed(String bizType, Long bizId) {
        Notification update = new Notification();
        update.setStatus("PROCESSED");
        
        this.update(update, new LambdaQueryWrapper<Notification>()
                .eq(Notification::getBizType, bizType)
                .eq(Notification::getBizId, bizId)
                .ne(Notification::getStatus, "PROCESSED"));
    }
}
