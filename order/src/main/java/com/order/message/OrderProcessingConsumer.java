package com.order.message;

import com.order.dto.events.PaymentSucceededEvent;
import com.order.service.IOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Consumer;

@Configuration
@RequiredArgsConstructor
public class OrderProcessingConsumer {

    private final IOrderService orderService;

    @Bean
    public Consumer<PaymentSucceededEvent> orderProcessing(){
        return orderService::confirmOrder;
    }
}
