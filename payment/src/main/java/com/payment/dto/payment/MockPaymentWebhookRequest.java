package com.payment.dto.payment;

import com.payment.entity.enums.ProviderPaymentOutcome;

import java.math.BigDecimal;

public record MockPaymentWebhookRequest(
        String paymentId,
        String providerOrderReference,
        String providerPaymentReference,
        ProviderPaymentOutcome outcome,
        BigDecimal amount,
        String failureReason
) {
}
