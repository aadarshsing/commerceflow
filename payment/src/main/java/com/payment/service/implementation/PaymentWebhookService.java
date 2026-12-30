package com.payment.service.implementation;


import com.payment.dto.payment.ProviderPaymentResult;
import com.payment.provider.PaymentProvider;
import com.payment.service.implementation.paymentFinalizationService.PaymentFinalizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PaymentWebhookService {

    private final PaymentProvider paymentProvider;
    private final PaymentFinalizationService finalizationService;

    public void handleWebhook(
            String rawPayload,
            String signature,
            String correlationId
    ){

        ProviderPaymentResult result = paymentProvider.verifyWebhook(
                rawPayload,
                signature
        );
        finalizationService.finalizePayment(
                result,
                correlationId
        );

    }
}
