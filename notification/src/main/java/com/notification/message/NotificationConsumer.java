package com.notification.message;


import com.notification.dto.CreateNotificationDto;
import com.notification.dto.NotificationEvent;
import com.notification.entity.enums.NotificationType;
import com.notification.service.INotificationService;
import org.commerceflow.dto.payment.event.PaymentFailedEvent;
import org.commerceflow.dto.payment.event.PaymentSucceededEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Consumer;

@Configuration
public class NotificationConsumer {

    @Autowired
    private INotificationService notificationService;


    @Bean
    public Consumer<NotificationEvent> notification(){

        return notificationEvent -> {

            CreateNotificationDto createNotificationDto = new CreateNotificationDto(
                    notificationEvent.customerId(),
                    notificationEvent.type(),
                    notificationEvent.channel(),
                    notificationEvent.subject(),
                    notificationEvent.message(),
                    notificationEvent.referenceId()
            );
            notificationService.createNotification(createNotificationDto);
        };
    }

    @Bean
    public Consumer<PaymentSucceededEvent> paymentSuccess(){
        return paymentSucceededEvent -> {

            CreateNotificationDto createNotificationDto = new CreateNotificationDto(
                    paymentSucceededEvent.customerId(),
                    NotificationType.PAYMENT_SUCCESS,
                    "POP UP",
                    "Payment",
                    "Payment verified Successfully",
                    paymentSucceededEvent.orderId().toString()

            );
            notificationService.createNotification(createNotificationDto);
        };
    }

    @Bean Consumer<PaymentFailedEvent> paymentFailed(){
        return paymentFailedEvent -> {
            CreateNotificationDto createNotificationDto = new CreateNotificationDto(
                    paymentFailedEvent.customerId(),
                    NotificationType.PAYMENT_FAILED,
                    "POP UP",
                    "Payment",
                    "Payment Failed",
                    paymentFailedEvent.orderId().toString()
            );
            notificationService.createNotification(createNotificationDto);
        };

    }

}
