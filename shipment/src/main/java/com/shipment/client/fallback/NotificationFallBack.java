package com.shipment.client.fallback;

import com.shipment.client.NotificationFeignClient;
import com.shipment.dto.ResponseDto;
import com.shipment.exception.ServiceUnavailableException;
import org.commerceflow.dto.notification.CreateNotificationDto;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class NotificationFallBack implements NotificationFeignClient {
    @Override
    public ResponseEntity<ResponseDto> createNotification(CreateNotificationDto createNotificationDto) {
        throw  new ServiceUnavailableException("Notification Service is currently unavailable");
    }
}
