package org.commerceflow.dto.payment.event;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentFailedEvent(
        String eventId,
        Long paymentId,
        Long orderId,
        Long customerId,
        BigDecimal amount,
        String correlationId,
        String idempotencyKey,
        String transactionReference,
        String failureReason,
        Instant occurredAt
) {
}
