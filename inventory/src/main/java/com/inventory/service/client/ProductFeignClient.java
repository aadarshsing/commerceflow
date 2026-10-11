package com.inventory.service.client;

import com.inventory.dto.catalog.ProductResponseDto;
import com.inventory.service.client.fallback.ProductFallback;
import jakarta.validation.constraints.NotNull;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "catalog",fallback = ProductFallback.class)
public interface ProductFeignClient {

    @GetMapping("/api/product")
    ResponseEntity<ProductResponseDto> getProductById(@NotNull(message = "id cannot be null")
                                                      @RequestParam Long id,
                                                      @RequestHeader("commerceflow-correlation-id") String correlationId);
}
