package com.payment.service.client.fallback;

import com.payment.dto.PaymentResponseDto;
import com.payment.exception.ServiceUnavailableException;
import com.payment.service.client.OrderFeignClient;
import feign.FeignException;
import org.commerceflow.dto.order.OrderResponseDto;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class OrderFallBack implements FallbackFactory<OrderFeignClient> {


    @Override
    public OrderFeignClient create(Throwable cause) {
        return new OrderFeignClient() {

            @Override
            public ResponseEntity<OrderResponseDto> getOrder(
                    Long id,
                    String correlationId) {

                String errorMessage = getErrorMessage(cause);

                throw new ServiceUnavailableException(errorMessage);
            }

            @Override
            public ResponseEntity<OrderResponseDto> confirmOrCancelOrder(
                    Long orderId,
                    PaymentResponseDto paymentResponseDto,
                    String idempotencyKey,
                    String correlationId) {

                String errorMessage = getErrorMessage(cause);

                throw new ServiceUnavailableException(errorMessage);
            }
        };
    }

    private String getErrorMessage(Throwable cause) {

        if (cause instanceof FeignException feignException) {
            String responseBody = feignException.contentUTF8();

            if (responseBody != null && !responseBody.isBlank()) {
                return responseBody;
            }
        }

        return cause.getMessage() != null
                ? cause.getMessage()
                : "Order Service is currently unavailable";
    }

}
