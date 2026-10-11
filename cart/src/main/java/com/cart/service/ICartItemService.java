package com.cart.service;


import com.cart.dto.cart.CartResponseDto;
import com.cart.dto.cart.CreateCartItemDto;
import com.cart.dto.cart.UpdateCartItemDto;

import java.util.List;

public interface ICartItemService {

    /**
     *
     * @param cartId
     * @param createCartItemDto
     * @param correlationId
     */
    void createCartItem(Long cartId, CreateCartItemDto createCartItemDto,String correlationId);

    /**
     *
     * @param cartId
     * @param createCartItemDtoList
     * @param correlationId
     */
    void createBulkCartItem(Long cartId, List<CreateCartItemDto> createCartItemDtoList,String correlationId);
    /**
     *
     * @param cartId
     * @param correlationId
     * @return -- it return the cart items based on cartItemId
     */
    CartResponseDto getCart(Long cartId,String correlationId);

    /**
     *
     * @param cartId
     * @param itemId
     * @param cartItemDto
     * @param correlationId
     * @return -- it returns update cartResponse
     */
    CartResponseDto updateCartItem(Long cartId, Long itemId, UpdateCartItemDto cartItemDto,String correlationId);

    /**
     *
     * @param cartId
     * @param itemId
     * @param correlationId
     */
    void deleteCartItem(Long cartId,Long itemId,String correlationId);

}
