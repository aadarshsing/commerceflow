package com.payment.service.client.fallback;

import com.payment.dto.ResponseDto;
import com.payment.exception.ServiceUnavailableException;
import com.payment.service.client.NotificationFeignClient;
import org.commerceflow.dto.notification.CreateNotificationDto;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class NotificationFallBack implements NotificationFeignClient {
    @Override
    public ResponseEntity<ResponseDto> createNotification(CreateNotificationDto createNotificationDto) {
        throw new ServiceUnavailableException(
                "Notification Service is currently unavailable"
        );
    }
}
