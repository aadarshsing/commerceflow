package com.shipment.client.fallback;

import com.shipment.client.CustomerFeignClient;
import com.shipment.exception.ServiceUnavailableException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class CustomerFallBack implements CustomerFeignClient {
    @Override
    public ResponseEntity<Boolean> checkCustomerExist(Long customerId, String correlationId) {
        throw new ServiceUnavailableException("Customer Service is currently unavailable");
    }
}
