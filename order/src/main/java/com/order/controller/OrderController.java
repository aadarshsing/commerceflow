package com.order.controller;


import com.order.dto.BuyNowRequest;
import com.order.dto.CartCheckOutRequest;
import com.order.dto.OrderResponseDto;
import com.order.dto.ResponseDto;
import com.order.entity.enums.OrderStatus;
import com.order.service.IOrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.commerceflow.dto.payment.PaymentResponseDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(path = "/api",produces = {MediaType.APPLICATION_JSON_VALUE})
@Validated
public class OrderController {

    Logger logger = LoggerFactory.getLogger(OrderController.class);

    @Autowired
    IOrderService orderService;

    @PostMapping("/orders/checkout")
    public ResponseEntity<OrderResponseDto>  createOrderFromCart(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("commerceflow-correlation-id") String correlationId,
            @Valid @RequestBody CartCheckOutRequest cartCheckOutRequest){

        logger.info("Order checkout request received. correlationId={}, customerId={}, cartId={}, shippingAddressId={}",
                correlationId,
                cartCheckOutRequest.customerId(),
                cartCheckOutRequest.cartId(),
                cartCheckOutRequest.shippingAddressId());
        logger.debug("Calling OrderService.createOrderFromCart. correlationId={}, cartId={}",
                correlationId,
                cartCheckOutRequest.cartId());
        OrderResponseDto orderResponseDto = orderService.createOrderFromCart(cartCheckOutRequest,correlationId,idempotencyKey);
        logger.info("OrderService.createOrderFromCart completed. correlationId={}, orderResponseDto={}",
                correlationId,
                orderResponseDto);

        return ResponseEntity.ok(orderResponseDto);
    }

    @PostMapping("/orders/buy-now")
    public ResponseEntity<OrderResponseDto> createOrderFromProduct(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("commerceflow-correlation-id") String correlationId,
            @Valid @RequestBody BuyNowRequest buyNowRequest){

        OrderResponseDto orderResponseDto = orderService.createOrderFromBuyNow(idempotencyKey,correlationId, buyNowRequest);
        return ResponseEntity.ok(orderResponseDto);
    }

    @PostMapping("/orders/{orderId}/confirm-cancel")
    public ResponseEntity<OrderResponseDto> confirmOrCancelOrder(
            @NotNull(message = "orderId cannot be null")
            @PathVariable
            Long orderId,
            @Valid @RequestBody
            PaymentResponseDto paymentResponseDto,
            @NotBlank(message = "idempotencyKey cannot be null, empty or blank")
            @RequestParam
            String idempotencyKey,
            @RequestHeader("commerceflow-correlation-id") String correlationId
    ){
        OrderResponseDto orderResponseDto = orderService.makeOrderConfirmOrCancel(orderId,paymentResponseDto,idempotencyKey,correlationId);
        return ResponseEntity.ok(orderResponseDto);
    }
    @GetMapping("/orders/{id}")
    public ResponseEntity<OrderResponseDto> getOrder(
            @NotNull(message = "orderId cannot be null")
            @PathVariable Long id,
            @RequestHeader("commerceflow-correlation-id") String correlationId){
        OrderResponseDto orderResponseDto = orderService.getOrderById(id,correlationId);
        return  ResponseEntity.ok(orderResponseDto);
    }
    @GetMapping("/orders/{orderId}/exist")
    public ResponseEntity<Boolean> checkOrder(
            @NotNull(message = "orderId cannot be null")
            @PathVariable Long orderId,
            @RequestHeader("commerceflow-correlation-id") String correlationId
    ){
        Boolean isPresent = orderService.checkOrder(orderId,correlationId);
        return ResponseEntity.ok(isPresent);
    }
    @GetMapping("/customers/{customerId}/orders")
    public ResponseEntity<Page<OrderResponseDto>> listOrdersByCustomer(
            @NotNull(message = "customerId cannot be null")
            @PathVariable Long customerId,
            @RequestHeader("commerceflow-correlation-id") String correlationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size){

        Page<OrderResponseDto> list = orderService.getOrdersByCustomerId(
                customerId,correlationId,
                page,
                size);
        return ResponseEntity.ok(list);

    }

    @PostMapping("/orders/{orderId}/status")
    public ResponseEntity<ResponseDto> updateOrderStatus(
            @NotNull(message = "orderId cannot be null")
            @PathVariable
            Long orderId,
            @NotNull(message = "status cannot be null")
            @RequestParam
            OrderStatus orderStatus,
            @RequestHeader("commerceflow-correlation-id") String correlationId){
        orderService.makeOrderTransition(orderId, orderStatus,correlationId);
        return ResponseEntity.status(HttpStatus.OK).body(
                new ResponseDto(
                        HttpStatus.OK.toString(),
                        "Status Transition happened successfully"
                )
        );
    }

    @PutMapping("/orders/{orderId}")
    public ResponseEntity<ResponseDto> cancelOrder(
            @NotNull(message = "orderId cannot be null")
            @PathVariable
            Long orderId,@RequestHeader("commerceflow-correlation-id") String correlationId){
        orderService.makeOrderTransition(orderId, OrderStatus.CANCELLED,correlationId);
        return ResponseEntity.status(HttpStatus.OK).body(
                new ResponseDto(
                        HttpStatus.OK.toString(),
                        "Ordern cancelled successfully"
                )
        );
    }

}
