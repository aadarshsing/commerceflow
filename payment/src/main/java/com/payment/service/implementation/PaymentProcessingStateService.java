package com.payment.service.implementation;


import com.payment.entity.Payment;
import com.payment.entity.enums.PaymentStatus;
import com.payment.exception.ResourceNotFoundException;
import com.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentProcessingStateService {

    private final PaymentRepository paymentRepository;

    @Transactional
    public Payment preparePayment(Long paymentId){

        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow(
                () -> new ResourceNotFoundException(
                        "Payment",
                        "paymentId",
                        paymentId.toString()
                )
        );
        if(payment.getStatus() == PaymentStatus.CANCELLED
                || payment.getStatus() == PaymentStatus.FAILED
        || payment.getStatus() == PaymentStatus.SUCCESS){
            return  null;
        } else if (payment.getStatus() == PaymentStatus.REFUND_PENDING
                || payment.getStatus() == PaymentStatus.REFUNDED) {
            throw new IllegalArgumentException("We cannot proceed as Payment Status is :"+ payment.getStatus());
        }
        if(payment.getProviderOrderReference() != null){
            return  null;
        }

        if(payment.getStatus() == PaymentStatus.PENDING){
            payment.setStatus(PaymentStatus.PROCESSING);
            paymentRepository.save(payment);
        }
        return payment;
    }

    @Transactional
    public void saveProviderSession(
            Long paymentId,
            String providerName,
            String providerOrderReference,
            String checkOutUrl
    ){
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow(
                () -> new ResourceNotFoundException(
                        "Payment",
                        "paymentId",
                        paymentId.toString()
                )
        );

        if(payment.getProviderOrderReference() != null){
            return;
        }

        payment.setProviderName(providerName);
        payment.setProviderOrderReference(providerOrderReference);
        payment.setCheckoutUrl(checkOutUrl);

        paymentRepository.save(payment);
    }
}
