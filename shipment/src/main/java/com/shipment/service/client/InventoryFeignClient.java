package com.shipment.service.client;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.commerceflow.dto.inventory.InventoryResponseDto;
import org.commerceflow.dto.inventory.UpdateInventoryDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "inventory")
public interface InventoryFeignClient {
    @PutMapping("api/inventories/{productId}/stock")
    ResponseEntity<InventoryResponseDto> updateStock(
            @NotNull(message = "productId cannot be null")
            @Positive(message = "productId must be greater than 0")
            @PathVariable Long productId,
            @NotBlank(message = "idempotencyKey cannot be null,empty or Blank")
            @RequestParam String idempotencyKey,
            @RequestHeader("commerceflow-correlation-id") String correlationId,
            @NotNull(message = "callFromOrder cannot be null")
            @RequestParam Boolean callFromOrder,
            @Valid @RequestBody UpdateInventoryDto updateInventoryDto);
}
