package com.shipment.client;

import com.shipment.client.fallback.OrderFallBack;
import com.shipment.config.RetryConfig;
import com.shipment.dto.ResponseDto;
import jakarta.validation.constraints.NotNull;
import org.commerceflow.dto.order.OrderResponseDto;
import org.commerceflow.enums.order.OrderStatus;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "order",
        fallback = OrderFallBack.class,
        configuration = RetryConfig.class
)
public interface OrderFeignClient {

    @GetMapping("api/orders/{orderId}/exist")
    ResponseEntity<Boolean> checkOrder(
            @NotNull(message = "orderId cannot be null")
            @PathVariable Long orderId,
            @RequestHeader("commerceflow-correlation-id") String correlationId
    );
    @GetMapping("api/orders/{id}")
    ResponseEntity<OrderResponseDto> getOrder(
            @NotNull(message = "orderId cannot be null")
            @PathVariable Long id,@RequestHeader("commerceflow-correlation-id") String correlationId);

    @PostMapping("api/orders/{orderId}/status")
    ResponseEntity<ResponseDto> updateOrderStatus(
            @NotNull(message = "orderId cannot be null")
            @PathVariable
            Long orderId,
            @NotNull(message = "status cannot be null")
            @RequestParam
            OrderStatus orderStatus,
            @RequestHeader("commerceflow-correlation-id") String correlationId);
}
