package org.commerceflow.dto.payment.event;


import org.commerceflow.enums.payment.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentProcessingRequestedEvent(
        String eventId,
        Long paymentId,
        Long orderId,
        Long customerId,
        BigDecimal amount,
        PaymentMethod paymentMethod,
        String correlationId,
        Instant occurredAt
) {
}
