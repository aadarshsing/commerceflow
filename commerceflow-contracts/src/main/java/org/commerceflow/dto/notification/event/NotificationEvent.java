package org.commerceflow.dto.notification.event;


import org.commerceflow.enums.notification.NotificationType;

public record NotificationEvent(
        Long customerId,
        NotificationType type,
        String channel,
        String subject,
        String message,
        String referenceId
) { }
