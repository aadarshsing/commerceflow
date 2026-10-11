package com.cart.service.client.fallback;

import com.cart.dto.catalog.ProductResponseDto;
import com.cart.exception.ServiceUnavailableException;
import com.cart.service.client.CatalogFeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;


@Component
public class CatalogFallBack implements CatalogFeignClient {
    @Override
    public ResponseEntity<ProductResponseDto> getProductById(Long id, String correlationId) {
        throw new ServiceUnavailableException("Catalog service is currently unavailable");
    }
}
