package com.payment.repository;

import com.payment.entity.OutboxEvent;
import com.payment.entity.enums.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;


import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent,Long> {

    List<OutboxEvent> findTop100ByStatusOrderByCreatedAtAsc(
            OutboxStatus status
    );
}
