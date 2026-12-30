package com.payment.message;


import com.payment.dto.event.PaymentProcessingRequestedEvent;
import com.payment.service.IPaymentProcessingService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Consumer;

@Configuration
@RequiredArgsConstructor
public class PaymentProcessingConsumer {

    private final IPaymentProcessingService paymentProcessingService;
    private final Logger logger = LoggerFactory.getLogger(PaymentProcessingConsumer.class);


    @Bean
    public Consumer<PaymentProcessingRequestedEvent> paymentProcessing(){
        return event -> {
            logger.info(
                    "Payment processing consumer invoked. paymentId={}, eventId={}",
                    event.paymentId(),
                    event.eventId()
            );

            paymentProcessingService.paymentProcess(event);
        };    }
}
