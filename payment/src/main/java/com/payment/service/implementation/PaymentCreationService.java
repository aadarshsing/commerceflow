package com.payment.service.implementation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.payment.dto.CreatePaymentDto;
import com.payment.dto.ResponseDto;
import com.payment.dto.event.PaymentProcessingRequestedEvent;
import com.payment.entity.OutboxEvent;
import com.payment.entity.Payment;
import com.payment.entity.enums.OutboxStatus;
import com.payment.mapper.PaymentMapper;
import com.payment.repository.OutboxEventRepository;
import com.payment.repository.PaymentRepository;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
@AllArgsConstructor
public class PaymentCreationService {

    private final PaymentRepository paymentRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final Logger  logger = LoggerFactory.getLogger(PaymentCreationService.class);


    @Transactional
    public Payment createPayment (
            String idempotencyKey,
            String correlationId,
            CreatePaymentDto createPaymentDto,
            BigDecimal amount
    ) throws JsonProcessingException {

        Payment payment = PaymentMapper.createPaymentDtoToPaymentMapper(
                createPaymentDto,
                new Payment()
        );
        var existingPayment = paymentRepository.findByIdempotencyKey(idempotencyKey);

        if (existingPayment.isPresent()) {

            payment = existingPayment.get();
            String[] parts = idempotencyKey.split("_");
            String orderId = parts[parts.length - 1];

            if (!orderId.equals(createPaymentDto.orderId().toString())) {
                logger.debug(
                        "Inside Payment Service: Wrong idempotency Key request detected for idempotencyKey={}, originalOrderId={}",
                        idempotencyKey,
                        createPaymentDto.orderId()
                );
                throw new IllegalArgumentException(
                        "Wrong idempotencyKey:  " + idempotencyKey + " with given Order ID: " + orderId
                );

            }
            logger.debug(
                    "Inside Payment Service: Duplicate payment request detected for idempotencyKey={}",
                    idempotencyKey
            );
            return payment;
        }

        payment.setAmount(amount);
        payment.setIdempotencyKey(idempotencyKey);
        payment = paymentRepository.save(payment);

        logger.debug(
                "Inside Payment Service: PaymentEntity Created: payment={}",
                payment
        );
        String eventId = UUID.randomUUID().toString();

        PaymentProcessingRequestedEvent event = new PaymentProcessingRequestedEvent(
                eventId,
                payment.getId(),
                payment.getOrderId(),
                payment.getCustomerId(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                correlationId,
                Instant.now()
        );
        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setEventId(eventId);
        outboxEvent.setAggregateType("PAYMENT");
        outboxEvent.setAggregateId(payment.getId().toString());
        outboxEvent.setEventType("PaymentProcessingRequested");
        outboxEvent.setPayload(objectMapper.writeValueAsString(event));
        outboxEvent.setStatus(OutboxStatus.PENDING);
        outboxEvent.setCreatedAt(Instant.now());

        outboxEvent = outboxEventRepository.save(outboxEvent);
        logger.debug(
                "Inside Payment Service: OutboxEvent Created: OutboxEvent={}",
                outboxEvent
        );
        return payment;
    }
}
