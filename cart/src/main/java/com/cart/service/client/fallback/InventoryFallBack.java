package com.cart.service.client.fallback;

import com.cart.dto.inventory.InventoryResponseDto;
import com.cart.exception.ServiceUnavailableException;
import com.cart.service.client.InventoryFeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class InventoryFallBack implements InventoryFeignClient {
    @Override
    public ResponseEntity<InventoryResponseDto> getInventory(Long productId, String correlationId) {
        throw new ServiceUnavailableException("Inventory service is currently unavailable");
    }
}
