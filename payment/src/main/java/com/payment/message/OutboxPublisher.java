package com.payment.message;


import com.payment.dto.event.PaymentFailedEvent;
import com.payment.dto.event.PaymentProcessingRequestedEvent;
import com.payment.dto.event.PaymentSucceededEvent;
import com.payment.entity.OutboxEvent;
import com.payment.entity.enums.OutboxStatus;
import com.payment.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final StreamBridge streamBridge;
    private final ObjectMapper objectMapper;
    private final Logger logger = LoggerFactory.getLogger(OutboxPublisher.class);


    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publishEvents() throws  Exception{

        List<OutboxEvent> events =
                outboxEventRepository.findTop100ByStatusOrderByCreatedAtAsc(
                        OutboxStatus.PENDING
                );

        for(OutboxEvent outboxEvent : events){

            boolean sent   = false;
            if("PaymentProcessingRequested".equals(outboxEvent.getEventType())){
                PaymentProcessingRequestedEvent payload =
                        objectMapper.readValue(
                                outboxEvent.getPayload(),
                                PaymentProcessingRequestedEvent.class
                        );
                sent = streamBridge.send("paymentProcessing-out-0",payload);
            }
            else if("PaymentSucceeded".equals(outboxEvent.getEventType())){
                PaymentSucceededEvent payload =
                        objectMapper.readValue(
                                outboxEvent.getPayload(),
                                PaymentSucceededEvent.class
                        );
                sent = streamBridge.send("paymentEvents-out-0",payload);

                logger.info(
                        "Outbox event send result: eventId={}, eventType={}, sent={}",
                        outboxEvent.getId(),
                        outboxEvent.getEventType(),
                        sent
                );
            }
            else if("PaymentFailed".equals(outboxEvent.getEventType())){
                PaymentFailedEvent payload =
                        objectMapper.readValue(
                                outboxEvent.getPayload(),
                                PaymentFailedEvent.class
                        );
                sent = streamBridge.send("paymentEvents-out-0",payload);
            }
            if(sent){
                outboxEvent.setStatus(OutboxStatus.PUBLISHED);
                outboxEvent.setPublishedAt(Instant.now());
                outboxEventRepository.save(outboxEvent);
            }


        }
    }
}
