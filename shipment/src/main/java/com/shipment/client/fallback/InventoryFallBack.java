package com.shipment.client.fallback;

import com.shipment.client.InventoryFeignClient;
import com.shipment.exception.ServiceUnavailableException;
import org.commerceflow.dto.inventory.InventoryResponseDto;
import org.commerceflow.dto.inventory.UpdateInventoryDto;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class InventoryFallBack implements InventoryFeignClient {
    @Override
    public ResponseEntity<InventoryResponseDto> updateStock(Long productId, String idempotencyKey, String correlationId, Boolean callFromOrder, UpdateInventoryDto updateInventoryDto) {
        throw new ServiceUnavailableException("Inventory Service is currently unavailable");
    }
}
