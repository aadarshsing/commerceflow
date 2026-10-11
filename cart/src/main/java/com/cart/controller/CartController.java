package com.cart.controller;


import com.cart.dto.cart.CartResponseDto;
import com.cart.dto.cart.CreateCartDto;
import com.cart.dto.cart.ResponseDto;
import com.cart.service.IcartService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(path = "/api",produces = {MediaType.APPLICATION_JSON_VALUE})
@Validated
public class CartController {

    @Autowired
    private IcartService cartService;

    @PostMapping("/carts")
    public ResponseEntity<ResponseDto> createCart(@Valid @RequestBody CreateCartDto createCartDto,
                                                  @RequestHeader("Idempotency-key") String idempotencyKey,
                                                  @RequestHeader("commerceflow-correlation-id") String correlationId) {
        cartService.createCart(createCartDto, idempotencyKey, correlationId);
        return new ResponseEntity<>(
                new ResponseDto(
                        HttpStatus.CREATED.toString(),
                        "cart is created Successfully"
                ),
                HttpStatus.CREATED
        );

    }
    @GetMapping("/carts/customer/{customerId}")
    public ResponseEntity<CartResponseDto> getCart(
            @NotNull(message = "customerId cannot be null")
            @PathVariable Long customerId,
            @RequestHeader("commerceflow-correlation-id") String correlationId){
        CartResponseDto cartResponseDto = cartService.getCart(customerId,correlationId);
        return ResponseEntity.ok(
                cartResponseDto
        );
    }
    @DeleteMapping("carts/{customerId}")
    public ResponseEntity<ResponseDto> deleteCartItems(
            @NotNull(message = "CartId cannot be null")
            @PathVariable Long customerId,
            @RequestHeader("commerceflow-correlation-id") String correlationId
    ){
        ResponseDto responseDto = cartService.deleteCartItems(customerId,correlationId);
        return ResponseEntity.ok(responseDto);
    }
    @DeleteMapping("carts/{customerId}/delete")
    public ResponseEntity<ResponseDto> deleteCart(
            @NotNull(message = "CartId cannot be null")
            @PathVariable Long customerId,
            @RequestHeader("commerceflow-correlation-id") String correlationId
            ){

        ResponseDto responseDto = cartService.deleteCart(customerId,correlationId);
        return ResponseEntity.ok(responseDto);

    }
}
