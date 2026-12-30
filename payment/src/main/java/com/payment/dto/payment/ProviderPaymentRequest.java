package com.payment.dto.payment;

import com.payment.entity.enums.PaymentMethod;

import java.math.BigDecimal;

public record ProviderPaymentRequest(
        Long paymentId,
        Long orderId,
        Long customerId,
        BigDecimal amount,
        PaymentMethod paymentMethod,
        String idempotencyKey
) {
}
