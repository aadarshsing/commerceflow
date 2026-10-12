package com.order.client.fallback;

import com.order.exception.ServiceUnavailableException;
import com.order.client.CatalogFeignClient;
import org.commerceflow.dto.catalog.ProductResponseDto;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class CatalogFallBack implements CatalogFeignClient {
    @Override
    public ResponseEntity<ProductResponseDto> getProductById(Long id, String correlationId) {
        throw new ServiceUnavailableException(
                "Catalog Service is currently unavailable"
        );
    }
}
