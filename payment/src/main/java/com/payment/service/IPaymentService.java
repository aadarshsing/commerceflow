package com.payment.service;


import com.payment.dto.CreatePaymentDto;
import com.payment.dto.PaymentResponseDto;
import com.payment.dto.ResponseDto;
import com.payment.entity.enums.PaymentMethod;
import com.payment.entity.enums.PaymentStatus;
import org.springframework.data.domain.Page;

import java.util.List;

public interface IPaymentService {

    /**
     *
     * @param paymentIdempotencyKey
     * @param correlationId
     * @param createPaymentDto
     */
    ResponseDto createPayment(String paymentIdempotencyKey,String correlationId,CreatePaymentDto createPaymentDto);

    /**
     *
     * @param paymentId
     * @param orderId
     * @param refundPaymentIdempotencyKey
     * @return
     */
    ResponseDto createRefundPayment(Long paymentId,Long orderId,String refundPaymentIdempotencyKey,String correlationId);
    /**
     *
     * @param customerId
     * @param correlationId
     * @param page
     * @param size
     * @param paymentStatus
     * @param paymentMethod
     * @return
     */
    Page<PaymentResponseDto> getPaymentByCustomer(
            Long customerId,
            String correlationId,
            int page,
            int size,
            PaymentStatus paymentStatus,
            PaymentMethod paymentMethod
            );

    /**
     *
     * @param orderId
     * @param correlationId
     * @return
     */
    List<PaymentResponseDto> getPaymentByOrder(Long orderId,String correlationId);

    /**
     *
     * @param id
     * @param correlationId
     * @return
     */
    PaymentResponseDto getPaymentById(Long id,String correlationId);

    /**
     *
     * @param id
     * @param correlationId
     * @return
     */
    ResponseDto updatePaymentStatus(Long id,PaymentStatus status,String correlationId);

    /**
     *
     * @param id
     * @param correlationId
     * @return
     */
    ResponseDto cancelPayment(Long id,String correlationId);

    /**
     *
     * @param orderId
     * @param paymentResponseDto
     * @param idempotencyKey
     * @param correlationId
     */
    void callOrderService(Long orderId,
                          PaymentResponseDto paymentResponseDto,
                          String idempotencyKey, String correlationId);


}
