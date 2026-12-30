package com.payment.service.implementation;

import com.payment.dto.event.PaymentProcessingRequestedEvent;
import com.payment.dto.payment.ProviderPaymentRequest;
import com.payment.dto.payment.ProviderPaymentSession;
import com.payment.entity.Payment;
import com.payment.entity.enums.PaymentStatus;
import com.payment.exception.ResourceNotFoundException;
import com.payment.provider.PaymentProvider;
import com.payment.repository.PaymentRepository;
import com.payment.service.IPaymentProcessingService;
import com.payment.service.IPaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentProcessingServiceImpl  implements IPaymentProcessingService {

    private final PaymentRepository paymentRepository;
    private final PaymentProcessingStateService paymentProcessingStateService;
    private final PaymentProvider paymentProvider;

    @Override
    public void paymentProcess(PaymentProcessingRequestedEvent paymentProcessingRequestedEvent) {
        
        log.info(
                "Processing payment. paymentId={}, eventId={}",
                paymentProcessingRequestedEvent.paymentId(),
                paymentProcessingRequestedEvent.eventId()
        );

        Payment payment = paymentProcessingStateService.preparePayment(paymentProcessingRequestedEvent.paymentId());

        if(payment == null){
            log.info(
                    "Payment already processed or provider session exists. paymentId={}",
                    paymentProcessingRequestedEvent.paymentId()
            );
            return;
        }

        if(!payment.getOrderId().equals(paymentProcessingRequestedEvent.orderId())
        || !payment.getCustomerId().equals(paymentProcessingRequestedEvent.customerId())
                || payment.getAmount().compareTo(paymentProcessingRequestedEvent.amount())!= 0
    || payment.getPaymentMethod() != paymentProcessingRequestedEvent.paymentMethod()){

            throw  new IllegalArgumentException(
                    "Payment event does not match persisted payment"
            );
        }

        ProviderPaymentRequest request = new ProviderPaymentRequest(
                payment.getId(),
                payment.getOrderId(),
                payment.getCustomerId(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                payment.getIdempotencyKey()
        );
        ProviderPaymentSession session =
                paymentProvider.createPaymentSession(request);

        paymentProcessingStateService.saveProviderSession(
                payment.getId(),
                session.providerName(),
                session.providerOrderReference(),
                session.checkoutUrl()
        );
        log.info(
                "Payment provider session created. paymentId={}, providerReference={}",
                payment.getId(),
                session.providerOrderReference()
        );


    }
}
