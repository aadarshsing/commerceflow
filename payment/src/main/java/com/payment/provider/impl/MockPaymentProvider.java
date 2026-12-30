package com.payment.provider.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.payment.dto.payment.MockPaymentWebhookRequest;
import com.payment.dto.payment.ProviderPaymentRequest;
import com.payment.dto.payment.ProviderPaymentResult;
import com.payment.dto.payment.ProviderPaymentSession;
import com.payment.provider.PaymentProvider;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;


@Service
@RequiredArgsConstructor
public class MockPaymentProvider implements PaymentProvider {

    private final Logger logger = LoggerFactory.getLogger(MockPaymentProvider.class);
    private final ObjectMapper objectMapper ;
    @Override
    public ProviderPaymentSession createPaymentSession(ProviderPaymentRequest request) {


        logger.info("Creating mock payment session for paymentId={}, amount={}",
                request.paymentId(),
                request.amount());

        String providerOrderReference =
                "MOCK_ORDER_PAYMENT_" + request.paymentId();

        String checkoutUrl =
                "mock://checkout/" + request.paymentId();

        return new ProviderPaymentSession(
                "MOCK",
                providerOrderReference,
                checkoutUrl
        );
    }

    @Override
    public ProviderPaymentResult verifyWebhook(String rawPayload, String signature) {


        if(!"mock-signature".equals(signature)){
            throw new IllegalArgumentException("" +
                    "Invalid mock webhook signature"
            );
        }
        try {
            MockPaymentWebhookRequest webhook =
                    objectMapper.readValue(
                            rawPayload,
                            MockPaymentWebhookRequest.class
                    );
            ProviderPaymentResult providerPaymentResult =new  ProviderPaymentResult(
                    webhook.providerOrderReference(),
                    webhook.providerPaymentReference(),
                    webhook.outcome(),
                    webhook.amount(),
                    webhook.failureReason()
            );
            logger.info("Inside MockPaymentProvider: providerPaymentResult:{}",providerPaymentResult);
            return providerPaymentResult;
        }
        catch (JsonProcessingException e) {
            throw new IllegalArgumentException(
                    "Invalid mock webhook payload",
                    e
            );
        }
    }
}
