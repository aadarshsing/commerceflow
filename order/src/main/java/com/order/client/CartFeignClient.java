package com.order.client;

import com.order.config.feign.FeignRetryConfig;
import com.order.dto.ResponseDto;
import com.order.client.fallback.CartFallBack;
import jakarta.validation.constraints.NotNull;
import org.commerceflow.dto.cart.CartResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "cart"
        ,configuration = FeignRetryConfig.class
        ,fallback = CartFallBack.class)
public interface CartFeignClient {

    @GetMapping("api/carts/{cartId}")
    ResponseEntity<CartResponseDto> getCart(
            @NotNull(message = "cartId cannot be null")
            @PathVariable Long cartId,
            @RequestHeader("commerceflow-correlation-id") String correlationId);

    @DeleteMapping("api/carts/{customerId}")
    ResponseEntity<ResponseDto> deleteCartItems(
            @NotNull(message = "CartId cannot be null")
            @PathVariable Long customerId,
            @RequestHeader("commerceflow-correlation-id") String correlationId
    );
}
