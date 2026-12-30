package com.payment.provider;

import com.payment.dto.payment.ProviderPaymentRequest;
import com.payment.dto.payment.ProviderPaymentResult;
import com.payment.dto.payment.ProviderPaymentSession;

public interface PaymentProvider {

    ProviderPaymentSession createPaymentSession(
            ProviderPaymentRequest providerPaymentRequest
    );

    ProviderPaymentResult verifyWebhook(
            String rawPayload,
            String signature
    );
}
