package com.payment.service.implementation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.payment.dto.CreatePaymentDto;
import com.payment.dto.PaymentResponseDto;
import com.payment.dto.ResponseDto;
import com.payment.entity.Payment;
import com.payment.entity.enums.PaymentMethod;
import com.payment.entity.enums.PaymentStatus;
import com.payment.exception.ResourceNotFoundException;
import com.payment.mapper.PaymentMapper;
import com.payment.repository.PaymentRepository;
import com.payment.service.IPaymentService;
import com.payment.service.client.NotificationFeignClient;
import com.payment.service.client.OrderFeignClient;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.commerceflow.dto.notification.CreateNotificationDto;
import org.commerceflow.dto.order.OrderResponseDto;
import org.commerceflow.enums.notification.NotificationType;
import org.commerceflow.enums.order.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements IPaymentService {
    private final Logger  logger = LoggerFactory.getLogger(PaymentServiceImpl.class);
    private  final PaymentRepository paymentRepository;
    private final OrderFeignClient orderFeignClient;
    private final NotificationFeignClient notificationFeignClient;
    private final PaymentCreationService paymentCreationService;


    @Override
    public ResponseDto createPayment(String paymentIdempotencyKey, String correlationId, CreatePaymentDto createPaymentDto) {
        logger.debug(
                "Inside Payment Service: Creating payment for orderId={}, customerId={}",
                createPaymentDto.orderId(),
                createPaymentDto.customerId()
        );
        try {
            OrderResponseDto orderResponseDto = orderFeignClient.getOrder(createPaymentDto.orderId(),correlationId).getBody();
            if (!(OrderStatus.CREATED).equals(orderResponseDto.orderStatus())) {
                throw new IllegalStateException("Order status is not valid as it is " + orderResponseDto.orderStatus());
            }
            if (!orderResponseDto.customerId().equals(createPaymentDto.customerId())) {
                throw new IllegalArgumentException("Order is not associated with given Customer " + createPaymentDto.customerId());
            }
            try {
                Payment payment = paymentCreationService.createPayment(
                        paymentIdempotencyKey,
                        correlationId,
                        createPaymentDto,
                        orderResponseDto.totalAmount()
                );
                return new ResponseDto(
                        HttpStatus.ACCEPTED.toString(),
                        "Payment request accepted. paymentId=" + payment.getId()
                                + ", status=" + payment.getStatus()
                );

            }
            catch (JsonProcessingException exception){
                throw  new RuntimeException("Unable to create payment event", exception);

            }
//            Optional<Payment> payment1 = paymentRepository.findByOrderIdAndPaymentStatus(createPaymentDto.orderId(), PaymentStatus.SUCCESS);
//            Optional<Payment> paymentCheck = paymentRepository.findByIdempotencyKey(paymentIdempotencyKey);
//            Payment payment = PaymentMapper.createPaymentDtoToPaymentMapper(createPaymentDto, new Payment());
//            if (payment1.isPresent()) {
//                payment = payment1.get();
//                logger.debug(
//                        "Inside Payment Service: Successful payment already exists for orderId={}",
//                        createPaymentDto.orderId()
//                );
//            }
//            else if (paymentCheck.isPresent()) {
//                payment = paymentCheck.get();
//                String[] parts = paymentIdempotencyKey.split("_");
//                String orderId = parts[parts.length - 1];
//                if(!orderId.equals(createPaymentDto.orderId())){
//                    logger.debug(
//                            "Inside Payment Service: Wrong idempotency Key request detected for idempotencyKey={}, originalOrderId={}",
//                            paymentIdempotencyKey,
//                            createPaymentDto.orderId()
//                    );
//                    return new ResponseDto(
//                            HttpStatus.BAD_REQUEST.toString(),
//                            "Wrong idempotencyKey with given Order ID"
//                    );
//
//                }
//                logger.debug(
//                        "Inside Payment Service: Duplicate payment request detected for idempotencyKey={}",
//                        paymentIdempotencyKey
//                );
//            }
//            else{
//                payment.setAmount(orderResponseDto.totalAmount());
//                payment.setIdempotencyKey(paymentIdempotencyKey);
//                payment = paymentRepository.save(payment);
//                logger.debug(
//                        "Inside Payment Service: Payment created successfully for orderId={}, paymentId={}",
//                        createPaymentDto.orderId(),
//                        payment.getId()
//                );
//                notificationFeignClient.createNotification(
//                        new CreateNotificationDto(
//                                createPaymentDto.customerId(),
//                                NotificationType.PAYMENT_SUCCESS,
//                                "SMS",
//                                "Order",
//                                "Payment is Success",
//                                createPaymentDto.orderId().toString()
//                        )
//                );
//            }
//            PaymentResponseDto paymentResponseDto = PaymentMapper.paymentToPaymentResponseDto(payment);
//            String idempotencyKey ="ORDER_CONFIRMATION_ORDER_ID_" +orderResponseDto.id() + "_PAYMENT_ID_"+payment.getId()+"_"+payment.getStatus();
//            logger.debug(
//                    "Inside Payment Service: Calling orderService for OrderConfirmation, orderId={},paymentId={}, paymentStatus={}",
//                    createPaymentDto.orderId(),
//                    payment.getId(),
//                    payment.getStatus()
//
//            );
//            try {
//                callOrderService(createPaymentDto.orderId(),paymentResponseDto,idempotencyKey,correlationId);
//            } catch (Exception e) {
//                logger.error(
//                        "Inside Payment Service: Order Service is down, orderId={},paymentId={},error={}",
//                        createPaymentDto.orderId(),
//                        payment.getId(),
//                        e.getMessage()
//
//                );
//                return new ResponseDto(
//                        HttpStatus.INTERNAL_SERVER_ERROR.toString(),
//                        "Order Service is down, orderId=" +createPaymentDto.orderId() + " Check Order Confirm or not if not initiate Payment refund with paymentId=" + payment.getId()
//                );
//            }
//            return new ResponseDto(
//                    HttpStatus.CREATED.toString(),
//                    PaymentStatus.SUCCESS.toString()
//            );
//        } catch (IllegalStateException e) {
//            logger.error(
//                    "Inside Payment Service: Payment failed due to invalid order state, orderId={}, message={}",
//                    createPaymentDto.orderId(),
//                    e.getMessage()
//            );
//            notificationFeignClient.createNotification(
//                    new CreateNotificationDto(
//                            createPaymentDto.customerId(),
//                            NotificationType.PAYMENT_FAILED,
//                            "SMS",
//                            "Order",
//                            "Payment Failed ",
//                            createPaymentDto.orderId().toString()
//                    )
//            );
//            throw new RuntimeException("Payment cannot created" + e);
//        } catch (IllegalArgumentException e) {
//            logger.error(
//                    "Inside Payment Service: Payment failed due to invalid request, orderId={}, message={}",
//                    createPaymentDto.orderId(),
//                    e.getMessage()
//            );
//            notificationFeignClient.createNotification(
//                    new CreateNotificationDto(
//                            createPaymentDto.customerId(),
//                            NotificationType.PAYMENT_FAILED,
//                            "SMS",
//                            "Order",
//                            "Payment Failed",
//                            createPaymentDto.orderId().toString()
//                    )
//            );
//            throw new RuntimeException("Payment cannot created");
        } catch (Exception e) {
            logger.error(
                    "Inside Payment Service: Payment creation failed, orderId={}, message={}",
                    createPaymentDto.orderId(),
                    e.getMessage(),
                    e
            );
            notificationFeignClient.createNotification(
                    new CreateNotificationDto(
                            createPaymentDto.customerId(),
                            NotificationType.PAYMENT_FAILED,
                            "SMS",
                            "Order",
                            "Payment Failed",
                            createPaymentDto.orderId().toString()
                    )
            );
            throw new RuntimeException(e.getMessage());

        }

    }

    @Override
    public ResponseDto createRefundPayment(Long paymentId, Long orderId, String refundPaymentIdempotencyKey, String correlationId) {

        logger.info("CorrelationId: {} - Starting refund payment for paymentId: {}, orderId: {}",
                correlationId, paymentId, orderId);

        Payment payment1 = paymentRepository.findByOrderIdAndPaymentStatus(orderId, PaymentStatus.SUCCESS).orElseThrow(
                () -> {
                    logger.warn("CorrelationId: {} - Successful payment not found for orderId: {}, paymentId: {}",
                            correlationId, orderId, paymentId);
                    return new ResourceNotFoundException("Payment", "PaymentId & PaymentStatus_Success",
                            paymentId.toString() + " , " + PaymentStatus.SUCCESS);
                }
        );

        if (!payment1.getId().equals(paymentId)) {
            logger.warn("CorrelationId: {} - PaymentId: {} is not associated with orderId: {}",
                    correlationId, paymentId, orderId);
            throw new IllegalArgumentException("Payment is not associated with given Order " + orderId);
        }

        Optional<Payment> refundPayment = paymentRepository.findByIdempotencyKey(refundPaymentIdempotencyKey);

        if (refundPayment.isPresent()) {
            logger.info("CorrelationId: {} - Refund already exists for idempotency key. Returning existing refund response for orderId: {}, paymentId: {}",
                    correlationId, orderId, paymentId);
            return new ResponseDto(
                    HttpStatus.CREATED.toString(),
                    PaymentStatus.REFUNDED.toString()
            );
        }

        Payment payment = PaymentMapper.createPaymentDtoToPaymentMapper(
                new CreatePaymentDto(
                        orderId,
                        payment1.getCustomerId(),
                        payment1.getPaymentMethod()
                ),
                new Payment());

        payment.setAmount(payment1.getAmount());
        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setIdempotencyKey(refundPaymentIdempotencyKey);

        paymentRepository.save(payment);

        logger.info("CorrelationId: {} - Refund payment saved successfully for orderId: {}, originalPaymentId: {}, refundPaymentId: {}, amount: {}",
                correlationId, orderId, paymentId, payment.getId(), payment.getAmount());

        notificationFeignClient.createNotification(
                new CreateNotificationDto(
                        payment1.getCustomerId(),
                        NotificationType.PAYMENT_REFUND,
                        "SMS",
                        "Order",
                        "Payment is Refunded to original Payment Account",
                        orderId.toString()
                )
        );

        logger.info("CorrelationId: {} - Refund notification sent successfully for orderId: {}, customerId: {}",
                correlationId, orderId, payment1.getCustomerId());

        logger.info("CorrelationId: {} - Refund payment completed successfully for orderId: {}, paymentId: {}",
                correlationId, orderId, payment.getId());

        return new ResponseDto(
                HttpStatus.CREATED.toString(),
                PaymentStatus.REFUNDED.toString()
        );
    }

    @Override
    public Page<PaymentResponseDto> getPaymentByCustomer(Long customerId, String correlationId, int page, int size, PaymentStatus paymentStatus, PaymentMethod paymentMethod) {

        logger.info("CorrelationId: {} - Fetching payments for customerId: {}, page: {}, size: {}, paymentStatus: {}, paymentMethod: {}",
                correlationId, customerId, page, size, paymentStatus, paymentMethod);

        Sort sort = null;
        if (paymentStatus != null) {
            logger.info("CorrelationId: {} - Sorting payments by status in descending order", correlationId);
            sort = Sort.by(
                    Sort.Direction.DESC, "status"
            );
        }
        else if (paymentMethod != null) {
            logger.info("CorrelationId: {} - Sorting payments by paymentMethod in descending order", correlationId);
            sort = Sort.by(
                    Sort.Direction.DESC, "paymentMethod"
            );
        }
        else {
            logger.info("CorrelationId: {} - Sorting payments by createdAt in descending order", correlationId);
            sort = Sort.by(
                    Sort.Direction.DESC, "createdAt"
            );
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                sort
        );

        Page<Payment> payments = paymentRepository.findByCustomerId(customerId, pageable);

        if (payments.isEmpty()) {
            logger.warn("CorrelationId: {} - No payments found for customerId: {}", correlationId, customerId);
            throw new ResourceNotFoundException("Payments", "CustomerId", customerId.toString());
        }

        logger.info("CorrelationId: {} - Retrieved {} payments for customerId: {}. Page: {}, totalPages: {}, totalElements: {}",
                correlationId, payments.getNumberOfElements(), customerId,
                payments.getNumber(), payments.getTotalPages(), payments.getTotalElements());

        return payments.map(PaymentMapper::paymentToPaymentResponseDto);
    }

    @Override
    public List<PaymentResponseDto> getPaymentByOrder(Long orderId, String correlationId) {

        logger.info("CorrelationId: {} - Fetching payments for orderId: {}", correlationId, orderId);

        List<Payment> payments = paymentRepository.findByOrderId(orderId);

        if (payments.isEmpty()) {
            logger.warn("CorrelationId: {} - Payment list is empty for orderId: {}", correlationId, orderId);
            throw new ResourceNotFoundException("Payments", "orderId", orderId.toString());
        }

        logger.info("CorrelationId: {} - Successfully retrieved {} payments for orderId: {}",
                correlationId, payments.size(), orderId);

        return payments.stream()
                .map(PaymentMapper::paymentToPaymentResponseDto)
                .toList();
    }

    @Override
    public PaymentResponseDto getPaymentById(Long id, String correlationId) {

        logger.info("CorrelationId: {} - Fetching payment by id: {}", correlationId, id);

        Payment payment = paymentRepository.findById(id).orElseThrow(
                () -> {
                    logger.warn("CorrelationId: {} - Payment not found for id: {}", correlationId, id);
                    return new ResourceNotFoundException("Payments", "orderId", id.toString());
                }
        );

        logger.info("CorrelationId: {} - Payment retrieved successfully for id: {}, status: {}",
                correlationId, id, payment.getStatus());

        return PaymentMapper.paymentToPaymentResponseDto(payment);
    }

    @Override
    public ResponseDto updatePaymentStatus(Long id, PaymentStatus status, String correlationId) {

        logger.info("CorrelationId: {} - Starting payment status update for paymentId: {}, targetStatus: {}",
                correlationId, id, status);

        Payment payment1 = paymentRepository.findById(id).orElseThrow(
                () -> {
                    logger.warn("CorrelationId: {} - Payment not found for paymentId: {}", correlationId, id);
                    return new ResourceNotFoundException("Payments", "orderId", id.toString());
                }
        );

        Optional<Payment> paymentWithStatus = paymentRepository.findByIdAndStatus(id, status);

        if (paymentWithStatus.isPresent()) {
            logger.warn("CorrelationId: {} - Payment already exists with paymentId: {} and status: {}",
                    correlationId, id, status);
            throw new IllegalStateException("Payment already Exist with given Status " + status.toString());
        }

        if (isValidTransition(payment1.getStatus(), status)) {

            logger.info("CorrelationId: {} - Valid payment status transition for paymentId: {} from {} to {}",
                    correlationId, id, payment1.getStatus(), status);

            Payment payment = payment1.toBuilder()
                    .id(null)
                    .status(status)
                    .transactionReference("TXN-" + UUID.randomUUID())
                    .build();

            payment = paymentRepository.save(payment);

            logger.info("CorrelationId: {} - Payment status updated successfully. Original paymentId: {}, new paymentId: {}, status: {}",
                    correlationId, id, payment.getId(), status);

            NotificationType notificationType = switch (status) {
                case PROCESSING -> NotificationType.PAYMENT_PROCESSING;
                case SUCCESS -> NotificationType.PAYMENT_SUCCESS;
                case PENDING -> NotificationType.PAYMENT_PENDING;
                case FAILED -> NotificationType.PAYMENT_FAILED;
                case REFUNDED -> NotificationType.PAYMENT_REFUND;
                case REFUND_PENDING -> NotificationType.PAYMENT_PENDING;
                case CANCELLED -> NotificationType.PAYMENT_CANCELLED;
            };

            logger.info("CorrelationId: {} - Sending payment status notification for paymentId: {}, orderId: {}, notificationType: {}",
                    correlationId, id, payment1.getOrderId(), notificationType);

            notificationFeignClient.createNotification(
                    new CreateNotificationDto(
                            payment1.getCustomerId(),
                            notificationType,
                            "SMS",
                            "Order",
                            "Payment is Success",
                            payment1.getOrderId().toString()
                    )
            );

            logger.info("CorrelationId: {} - Payment status notification sent successfully for paymentId: {}",
                    correlationId, id);

            return new ResponseDto(
                    HttpStatus.OK.toString(),
                    payment.getStatus().toString()
            );
        }
        else {
            logger.warn("CorrelationId: {} - Invalid payment status transition for paymentId: {} from {} to {}",
                    correlationId, id, payment1.getStatus(), status);

            throw new IllegalStateException(
                    "Invalid payment status transition from "
                            + payment1.getStatus() + " to " + status
            );
        }
    }

    @Override
    public ResponseDto cancelPayment(Long id, String correlationId) {

        logger.info("CorrelationId: {} - Starting payment cancellation for paymentId: {}",
                correlationId, id);

        Payment payment1 = paymentRepository.findById(id).orElseThrow(
                () -> {
                    logger.warn("CorrelationId: {} - Payment not found for paymentId: {}",
                            correlationId, id);
                    return new ResourceNotFoundException("Payments", "orderId", id.toString());
                }
        );

        Optional<Payment> cancelledPayment = paymentRepository.findByIdAndStatus(id, PaymentStatus.CANCELLED);

        if (cancelledPayment.isPresent()) {
            logger.warn("CorrelationId: {} - Payment already exists with paymentId: {} and status: {}",
                    correlationId, id, PaymentStatus.CANCELLED);
            throw new IllegalStateException("Payment already Exist with given Status " + PaymentStatus.CANCELLED);
        }

        if (isValidTransition(payment1.getStatus(), PaymentStatus.CANCELLED)) {

            logger.info("CorrelationId: {} - Valid payment status transition for paymentId: {} from {} to {}",
                    correlationId, id, payment1.getStatus(), PaymentStatus.CANCELLED);

            Payment payment = payment1.toBuilder()
                    .id(null)
                    .status(PaymentStatus.CANCELLED)
                    .transactionReference("TXN-" + UUID.randomUUID())
                    .build();

            paymentRepository.save(payment);

            logger.info("CorrelationId: {} - Payment cancellation saved successfully. Original paymentId: {}, new paymentId: {}",
                    correlationId, id, payment.getId());

            logger.info("CorrelationId: {} - Sending payment cancellation notification for paymentId: {}, orderId: {}, customerId: {}",
                    correlationId, id, payment1.getOrderId(), payment1.getCustomerId());

            notificationFeignClient.createNotification(
                    new CreateNotificationDto(
                            payment1.getCustomerId(),
                            NotificationType.PAYMENT_CANCELLED,
                            "SMS",
                            "Order",
                            "Payment is Success",
                            payment1.getOrderId().toString()
                    )
            );

            logger.info("CorrelationId: {} - Payment cancellation notification sent successfully for paymentId: {}",
                    correlationId, id);

            return new ResponseDto(
                    HttpStatus.OK.toString(),
                    PaymentStatus.CANCELLED.toString()
            );
        }
        else {
            logger.warn("CorrelationId: {} - Invalid payment status transition for paymentId: {} from {} to {}",
                    correlationId, id, payment1.getStatus(), PaymentStatus.CANCELLED);

            throw new IllegalStateException(
                    "Invalid payment status transition from "
                            + payment1.getStatus() + " to " + PaymentStatus.CANCELLED
            );
        }
    }

    @Retry(name = "OrderRetry",fallbackMethod = "OrderServiceFallBack")
    @Override
    public void callOrderService(Long orderId, PaymentResponseDto paymentResponseDto, String idempotencyKey, String correlationId) {
        orderFeignClient.confirmOrCancelOrder(orderId,paymentResponseDto,idempotencyKey,correlationId);
    }

    public void OrderServiceFallBack(Long orderId, PaymentResponseDto paymentResponseDto, String idempotencyKey, String correlationId,Exception e){
        logger.error(
                "CorrelationId: {} - Order service call failed after retries for orderId: {}",
                correlationId,
                orderId,
                e
        );

        throw new IllegalStateException(
                "Order service call failed after retries for orderId: " + orderId,
                e
        );
    }

    public boolean isValidTransition(PaymentStatus currentStatus,
                                     PaymentStatus status) {

        if (currentStatus == PaymentStatus.PENDING) {

            if (status == PaymentStatus.SUCCESS ||
                    status == PaymentStatus.FAILED ||
                    status == PaymentStatus.CANCELLED) {
                return true;
            }

            return false;

        } else if (currentStatus == PaymentStatus.SUCCESS) {

            if (status == PaymentStatus.REFUNDED) {
                return true;
            }

            return false;

        } else if (currentStatus == PaymentStatus.FAILED) {

            if (status == PaymentStatus.PENDING) {
                return true;
            }

            return false;

        } else if (currentStatus == PaymentStatus.CANCELLED) {


            return false;

        } else if (currentStatus == PaymentStatus.REFUNDED) {

            return false;
        }

        return false;
    }
}
