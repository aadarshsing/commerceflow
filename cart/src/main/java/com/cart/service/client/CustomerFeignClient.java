package com.cart.service.client;

import com.cart.service.client.fallback.CustomerFallBack;
import jakarta.validation.constraints.NotNull;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "customer",fallback = CustomerFallBack.class)
public interface CustomerFeignClient {
    @GetMapping("api/customer/{customerId}")
    public ResponseEntity<Boolean> checkCustomerExist(@PathVariable @NotNull(message = "customerId cannot be null") Long customerId,
                                                      @RequestHeader("commerceflow-correlation-id") String correlationId);
}
