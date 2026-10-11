package com.inventory.service.client.fallback;

import com.inventory.dto.catalog.ProductResponseDto;
import com.inventory.exception.ServiceUnavailableException;
import com.inventory.service.client.ProductFeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class ProductFallback implements ProductFeignClient {

    @Override
    public ResponseEntity<ProductResponseDto> getProductById(Long id, String correlationId) {
        throw new ServiceUnavailableException(
                "Product Service is currently unavailable"
        );
    }
}
