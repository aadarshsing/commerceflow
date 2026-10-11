package com.order.client.fallback;

import com.order.exception.ServiceUnavailableException;
import com.order.client.InventoryFeignClient;
import jakarta.validation.constraints.NotBlank;
import org.commerceflow.dto.inventory.InventoryResponseDto;
import org.commerceflow.dto.inventory.UpdateInventoryDto;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class InventoryFallBack implements InventoryFeignClient {
    @Override
    public ResponseEntity<InventoryResponseDto> updateStock(Long productId, @NotBlank(message = "idempotencyKey cannot be null,empty or Blank") String idempotencyKey, String correlationId, Boolean callFromOrder, UpdateInventoryDto updateInventoryDto) {
        throw new ServiceUnavailableException(
                "Inventory Service is currently unavailable"
        );
    }
}
