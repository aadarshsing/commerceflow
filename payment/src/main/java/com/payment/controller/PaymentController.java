package com.payment.controller;


import com.payment.dto.CreatePaymentDto;
import com.payment.dto.PaymentResponseDto;
import com.payment.dto.ResponseDto;
import com.payment.entity.enums.PaymentMethod;
import com.payment.entity.enums.PaymentStatus;
import com.payment.service.IPaymentService;
import com.payment.service.implementation.PaymentWebhookService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController
@RequestMapping(path = "/api")
@Validated
public class PaymentController {

    @Autowired
    IPaymentService paymentService;

    @Autowired
    PaymentWebhookService paymentWebhookService;

    @PostMapping("/payments")
    ResponseEntity<ResponseDto> createPayment(
            @NotNull(message = "paymentIdempotencyKey cannot be null")
            @RequestHeader("idempotency-key")
            String paymentIdempotencyKey,
            @RequestHeader("commerceflow-correlation-id") String correlationId,
            @RequestBody CreatePaymentDto createPaymentDto){

        ResponseDto responseDto = paymentService.createPayment(paymentIdempotencyKey,correlationId, createPaymentDto);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(responseDto);
    }
    @PostMapping("/payments/{paymentId}/{orderId}/refund")
    ResponseEntity<ResponseDto> createRefundPayment(
            @NotNull(message = "payment id cannot be null")
            @PathVariable Long paymentId,
            @NotNull(message = "orderId cannot be null")
            @PathVariable Long orderId,
            @NotBlank(message = "refundPaymentIdempotencyKey cannot be blank empty or null")
            @RequestParam String refundPaymentIdempotencyKey,
            @RequestHeader("commerceflow-correlation-id") String correlationId){

        ResponseDto responseDto = paymentService.createRefundPayment(paymentId,orderId,refundPaymentIdempotencyKey,correlationId);
        return ResponseEntity.status(HttpStatus.CREATED).body(responseDto);
    }

    @GetMapping("/payments/{paymentId}")
    ResponseEntity<PaymentResponseDto> getPaymentById(
            @NotNull(message = "payment id cannot be null")
            @PathVariable Long paymentId,@RequestHeader("commerceflow-correlation-id") String correlationId){
         PaymentResponseDto paymentResponseDto = paymentService.getPaymentById(paymentId,correlationId);
         return ResponseEntity.ok(paymentResponseDto);
    }

    @GetMapping("/orders/{orderId}/payments")
    ResponseEntity<List<PaymentResponseDto>> getPaymentByOrder(
            @NotNull(message = "order id cannot be null")
            @PathVariable Long orderId,@RequestHeader("commerceflow-correlation-id") String correlationId){
        List<PaymentResponseDto> paymentResponseDtoList = paymentService.getPaymentByOrder(orderId,correlationId);
        return ResponseEntity.ok(paymentResponseDtoList);
    }

    @PatchMapping("/payments/{paymentId}/status")
    ResponseEntity<ResponseDto> updatePaymentStatus(
            @NotNull(message = "payment id cannot be null")
            @PathVariable Long paymentId,
            @NotNull(message = "Payment status cannot be null")
            @RequestParam PaymentStatus status,
            @RequestHeader("commerceflow-correlation-id") String correlationId){

        ResponseDto responseDto = paymentService.updatePaymentStatus(paymentId,status,correlationId);
        return ResponseEntity.ok(responseDto);

    }
    @GetMapping("/customers/{customerId}/payments")
    ResponseEntity<Page<PaymentResponseDto>> getCustomerPayments(
            @NotNull(message = "customerId cannot be null")
            @PathVariable Long customerId,
            @RequestHeader("commerceflow-correlation-id") String correlationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) PaymentStatus paymentStatus,
            @RequestParam(required = false) PaymentMethod paymentMethod){
        Page<PaymentResponseDto> paymentResponseDtoList = paymentService.getPaymentByCustomer(
                customerId,correlationId, page, size, paymentStatus, paymentMethod);

        return ResponseEntity.ok(paymentResponseDtoList);
    }

    @PostMapping("/payments/{paymentId}/cancel")
    ResponseEntity<ResponseDto> cancelPayment(
            @NotNull(message = "Payment id cannot be null")
            @PathVariable Long paymentId,@RequestHeader("commerceflow-correlation-id") String correlationId){
        ResponseDto responseDto = paymentService.cancelPayment(paymentId,correlationId);
        return ResponseEntity.ok(responseDto);
    }

    @PostMapping("/payments/webhook")
    public  ResponseEntity<Void> handlePaymentWebhook(
            @RequestBody String rawPayload,
            @RequestHeader("X-Provider-Signature") String signature,
            @RequestHeader(
                    value = "commerceflow-correlation-id",
                    required = false
            ) String correlationId
    ){
        paymentWebhookService.handleWebhook(
                rawPayload, signature, correlationId);
        return ResponseEntity.ok().build();
    }

}
