package com.notification.dto;


import com.notification.entity.enums.NotificationType;

public record NotificationEvent(
        Long customerId,
        NotificationType type,
        String channel,
        String subject,
        String message,
        String referenceId
) { }
