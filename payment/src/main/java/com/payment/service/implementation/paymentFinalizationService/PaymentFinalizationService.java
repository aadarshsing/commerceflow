package com.payment.service.implementation.paymentFinalizationService;

import com.payment.dto.event.PaymentFailedEvent;
import com.payment.dto.event.PaymentSucceededEvent;
import com.payment.dto.payment.ProviderPaymentResult;
import com.payment.entity.OutboxEvent;
import com.payment.entity.Payment;
import com.payment.entity.enums.OutboxStatus;
import com.payment.entity.enums.PaymentStatus;
import com.payment.entity.enums.ProviderPaymentOutcome;
import com.payment.exception.ResourceNotFoundException;
import com.payment.repository.OutboxEventRepository;
import com.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import java.time.Instant;
import java.util.UUID;


@Service
@RequiredArgsConstructor
public class PaymentFinalizationService {

    private final PaymentRepository paymentRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final Logger logger = LoggerFactory.getLogger(PaymentFinalizationService.class);
    
    @Transactional
    public void finalizePayment(
            ProviderPaymentResult result,
            String correlationId
    ) {

        Payment payment = paymentRepository.findByProviderOrderReferenceForUpdate(
                result.providerOrderReference()
        ).orElseThrow(
                () -> new ResourceNotFoundException(
                      "Payment",
                      "ProviderOrderReference",
                      result.providerOrderReference()
                ));

        if(result.amount() == null || payment.getAmount().compareTo(result.amount()) != 0){
            throw  new IllegalArgumentException(
                    "Provider payment amount does not match payment amount"
            );
        }

        if(payment.getStatus() == PaymentStatus.SUCCESS || payment.getStatus() == PaymentStatus.FAILED){

            logger.info("Payment already finalized. paymentId={}, status={}, correlationId={}",
                    payment.getId(),
                    payment.getStatus(),
                    correlationId);

            return;
        }

        if(payment.getStatus() != PaymentStatus.PROCESSING){
            throw new IllegalStateException(
                    "Payment is not in PROCESSING state"
            );
        }
        if(result.outcome() == ProviderPaymentOutcome.SUCCESS){
            if(result.providerPaymentReference() == null || result.providerPaymentReference().isBlank()){
                throw new IllegalArgumentException(
                        "Provider transaction reference is missing"
                );
            }
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setTransactionReference(result.providerPaymentReference());

            PaymentSucceededEvent event = new PaymentSucceededEvent(
                    UUID.randomUUID().toString(),
                    payment.getId(),
                    payment.getOrderId(),
                    payment.getCustomerId(),
                    payment.getAmount(),
                    correlationId,
                    "Order_" + payment.getOrderId() +  "_Payment_"+payment.getId()+ "_status_" + payment.getStatus(),
                    payment.getTransactionReference(),
                    Instant.now()
            );
            try {
                saveOutBoxEvent(
                        event.eventId(),
                        payment,
                        "PaymentSucceeded",
                        event
                );
            } catch (JacksonException e) {
                throw new RuntimeException(e);
            }
        }
        else{
            payment.setStatus(PaymentStatus.FAILED);

            if(result.providerPaymentReference() != null){
                payment.setTransactionReference(result.providerPaymentReference());
            }
            PaymentFailedEvent event = new PaymentFailedEvent(
                    UUID.randomUUID().toString(),
                    payment.getId(),
                    payment.getOrderId(),
                    payment.getCustomerId(),
                    payment.getAmount(),
                    correlationId,
                    "Order_" + payment.getOrderId() +  "_Payment_"+payment.getId()+ "_status_" + payment.getStatus(),
                    payment.getTransactionReference(),
                    result.failureReason(),
                    Instant.now()
            );
            try {
                saveOutBoxEvent(
                        event.eventId(),
                        payment,
                        "PaymentFailed",
                        event
                );
            } catch (JacksonException e) {
                throw new RuntimeException(e);
            }
        }
        paymentRepository.save(payment);
        logger.info("Payment finalized. paymentId={}, status={}, correlationId={}",
                payment.getId(),
                payment.getStatus(),
                correlationId
        );

    }

    private void saveOutBoxEvent(
            String eventId,
            Payment payment,
            String eventType,
            Object payload){
        OutboxEvent outboxEvent = new OutboxEvent();

        outboxEvent.setEventId(eventId);
        outboxEvent.setAggregateType("PAYMENT");
        outboxEvent.setAggregateId(payment.getId().toString());
        outboxEvent.setEventType(eventType);
        outboxEvent.setPayload(
                objectMapper.writeValueAsString(payload)
        );
        outboxEvent.setStatus(OutboxStatus.PENDING);
        outboxEvent.setCreatedAt(Instant.now());

        outboxEventRepository.save(outboxEvent);

    }
}
