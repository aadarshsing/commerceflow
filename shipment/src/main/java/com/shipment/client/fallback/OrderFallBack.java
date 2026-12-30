package com.shipment.client.fallback;

import com.shipment.client.OrderFeignClient;
import com.shipment.dto.ResponseDto;
import com.shipment.exception.ServiceUnavailableException;
import org.commerceflow.dto.order.OrderResponseDto;
import org.commerceflow.enums.order.OrderStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class OrderFallBack implements OrderFeignClient {
    @Override
    public ResponseEntity<Boolean> checkOrder(Long orderId, String correlationId) {
        throw new ServiceUnavailableException("Order Service is currently unavailable");
    }

    @Override
    public ResponseEntity<OrderResponseDto> getOrder(Long id, String correlationId) {
        throw new ServiceUnavailableException("Order Service is currently unavailable");
    }

    @Override
    public ResponseEntity<ResponseDto> updateOrderStatus(Long orderId, OrderStatus orderStatus, String correlationId) {
        throw new ServiceUnavailableException("Order Service is currently unavailable");
    }


}
