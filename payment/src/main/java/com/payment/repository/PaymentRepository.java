package com.payment.repository;


import com.payment.entity.Payment;
import com.payment.entity.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment,Long> {

    @Query("""
            SELECT pay FROM Payment pay
            WHERE pay.orderId = ?1
            """)
    List<Payment> findByOrderId(Long orderId);

    @Query("""
            SELECT pay FROM Payment pay
            WHERE pay.customerId = ?1
            """)
    Page<Payment>findByCustomerId(Long customerId, Pageable pageable);

    @Query("""
            SELECT pay FROM Payment pay
            WHERE pay.orderId = ?1
            AND pay.status = ?2
            """)
    Optional<Payment> findByOrderIdAndPaymentStatus(Long orderId, PaymentStatus status);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findByIdAndStatus(Long id,PaymentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from Payment p where p.id = :paymentId
            """)
    Optional<Payment> findByIdForUpdate(
            @Param("paymentId") Long paymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p FROM Payment p
        WHERE p.providerOrderReference = :providerReference
        """)
    Optional<Payment> findByProviderOrderReferenceForUpdate(
            @Param("providerReference") String providerReference
    );

}
