package com.cart.service;


import com.cart.dto.cart.CartResponseDto;
import com.cart.dto.cart.CreateCartDto;
import com.cart.dto.cart.ResponseDto;

public interface IcartService {
    /**
     *
     * @param createCartDto
     * @param idempotencyKey
     * @param correlationId
     */
    void createCart(CreateCartDto createCartDto,String idempotencyKey,String correlationId);

    /***
     *
     * @param customerId
     * @param correlationId
     * @return :- it return cart data corresponding to customer Id
     */
    CartResponseDto getCart(Long customerId,String correlationId);

    /**
     *
     * @param customerId
     * @param correlationId
     * @return responseDto whether cart is deleted or not
     */
    ResponseDto deleteCartItems(Long customerId,String correlationId);

    /**
     *
     * @param customerId
     * @param correlationId
     * @return
     */
    ResponseDto deleteCart(Long customerId,String correlationId);
}
