package com.order.service;


import com.order.dto.BuyNowRequest;
import com.order.dto.CartCheckOutRequest;
import com.order.dto.OrderResponseDto;
import com.order.dto.events.PaymentSucceededEvent;
import com.order.entity.enums.OrderStatus;
import org.commerceflow.dto.payment.PaymentResponseDto;
import org.springframework.data.domain.Page;

public interface IOrderService {


    /**
     *
     * @param id
     * @param correlationId
     * @return : it returns the order given by id
     */
    OrderResponseDto getOrderById(Long id,String correlationId);

    /**
     *
     * @param customerId
     * @param correlationId
     * @param page
     * @param size
     * @return : it returns the list of orders of given customerId
     */
    Page<OrderResponseDto> getOrdersByCustomerId(Long customerId,String correlationId, int page, int size);
    /**
     *
     * @param cartCheckOutRequest
     * @param correlationId
     * @param idempotencyKey
     */
    OrderResponseDto createOrderFromCart(CartCheckOutRequest cartCheckOutRequest, String correlationId,String idempotencyKey);

    /**
     *
     * @param idempotencyKey
     * @param correlationId
     * @param buyNowRequest
     * @return
     */
    OrderResponseDto createOrderFromBuyNow(String idempotencyKey,String correlationId,BuyNowRequest buyNowRequest);

    /**
     *
     * @param orderId
     * @param paymentResponseDto
     * @param idempotencyKey
     * @param correlationId
     * @return - it return orderResponseDto
     */
    OrderResponseDto makeOrderConfirmOrCancel(Long orderId, PaymentResponseDto paymentResponseDto, String idempotencyKey,String correlationId);
    /**
     *
     * @param orderId
     * @param orderStatus
     * @param correlationId
     */

    void makeOrderTransition(Long orderId, OrderStatus orderStatus,String correlationId);

    /**
     *
     * @param paymentSucceededEvent
     */
    void confirmOrder(PaymentSucceededEvent paymentSucceededEvent);

    /**
     *
     * @param orderId
     * @param correlationId
     * @return
     */
    Boolean checkOrder(Long orderId,String correlationId);


}
