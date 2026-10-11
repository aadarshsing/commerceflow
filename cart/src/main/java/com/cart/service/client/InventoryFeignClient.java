package com.cart.service.client;

import com.cart.dto.inventory.InventoryResponseDto;
import com.cart.service.client.fallback.InventoryFallBack;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "inventory",fallback = InventoryFallBack.class)
public interface InventoryFeignClient {

    @GetMapping("api/inventories/{productId}")
    ResponseEntity<InventoryResponseDto> getInventory(@NotNull(message = "productId cannot be null")
                                                      @Positive(message = "productId must be greater than 0")
                                                      @PathVariable Long productId,
                                                      @RequestHeader("commerceflow-correlation-id") String correlationId);
}
