package com.order.client.fallback;

import com.order.dto.ResponseDto;
import com.order.exception.ServiceUnavailableException;
import com.order.client.ShipmentFeignClient;
import feign.FeignException;
import org.commerceflow.dto.shipment.CreateShipmentDto;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class ShipmentFallBack implements FallbackFactory<ShipmentFeignClient> {

    @Override
    public ShipmentFeignClient create(Throwable cause) {
        return (shipmentIdempotencyKey, correlationId, createShipmentDto) -> {

            String errorMessage = cause.getMessage();

            if (cause instanceof FeignException feignException) {
                errorMessage = feignException.contentUTF8();
            }

            throw new ServiceUnavailableException(errorMessage);
        };
    }
}
