package com.payment.service;

import com.payment.dto.event.PaymentProcessingRequestedEvent;

public interface IPaymentProcessingService {

    void paymentProcess(PaymentProcessingRequestedEvent paymentProcessingRequestedEvent);
}
