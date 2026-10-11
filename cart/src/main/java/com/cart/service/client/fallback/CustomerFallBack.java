package com.cart.service.client.fallback;

import com.cart.exception.ServiceUnavailableException;
import com.cart.service.client.CustomerFeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class CustomerFallBack implements CustomerFeignClient {
    @Override
    public ResponseEntity<Boolean> checkCustomerExist(Long customerId, String correlationId) {
        throw new ServiceUnavailableException("Customer service is currently unavailable");
    }
}
