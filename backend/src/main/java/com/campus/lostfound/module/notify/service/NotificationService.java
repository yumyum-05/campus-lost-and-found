package com.campus.lostfound.module.notify.service;

import com.campus.lostfound.module.notify.entity.SysNotification;
import com.campus.lostfound.module.notify.mapper.SysNotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final SysNotificationMapper notificationMapper;

    public void send(Long userId, String bizType, Long bizId, String title, String content) {
        if (userId == null) return;
        SysNotification n = new SysNotification();
        n.setUserId(userId);
        n.setBizType(bizType);
        n.setBizId(bizId);
        n.setTitle(title);
        n.setContent(content);
        n.setIsRead(0);
        n.setCreatedAt(LocalDateTime.now());
        notificationMapper.insert(n);
    }
}
