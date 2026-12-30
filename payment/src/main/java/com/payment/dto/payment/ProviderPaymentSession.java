package com.payment.dto.payment;

public record ProviderPaymentSession(
        String providerName,
        String providerOrderReference,
        String checkoutUrl
) {
}
