package com.order.service.implementation;

import com.order.client.*;
import com.order.dto.CartCheckOutRequest;
import com.order.dto.BuyNowRequest;
import com.order.dto.OrderResponseDto;
import com.order.dto.ResponseDto;
import com.order.dto.events.PaymentSucceededEvent;
import com.order.entity.Order;
import com.order.entity.OrderAddress;
import com.order.entity.OrderItem;
import com.order.entity.enums.*;
import com.order.exception.ResourceNotActiveException;
import com.order.exception.ResourceNotFoundException;
import com.order.exception.ServiceUnavailableException;
import com.order.mapper.AddressMapper;
import com.order.mapper.OrderMapper;
import com.order.repository.OrderRepository;
import com.order.service.IOrderService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.commerceflow.dto.cart.CartItemResponseDto;
import org.commerceflow.dto.cart.CartResponseDto;
import org.commerceflow.dto.catalog.ProductResponseDto;
import org.commerceflow.dto.customer.AddressResponseDto;
import org.commerceflow.dto.inventory.UpdateInventoryDto;
import org.commerceflow.dto.notification.CreateNotificationDto;
import org.commerceflow.dto.notification.event.NotificationEvent;
import org.commerceflow.dto.payment.PaymentResponseDto;
import org.commerceflow.dto.shipment.CreateShipmentDto;
import org.commerceflow.enums.cart.CartStatus;
import org.commerceflow.enums.inventory.InventoryOperation;
import org.commerceflow.enums.notification.NotificationType;
import org.commerceflow.enums.payment.PaymentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;


@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements IOrderService {
    private final Logger logger = LoggerFactory.getLogger(OrderServiceImpl.class);

    private final CartFeignClient cartFeignClient;
    private final InventoryFeignClient inventoryFeignClient;
    private final CustomerFeignClient customerFeignClient;
    private final OrderRepository orderRepository;
    private final CatalogFeignClient catalogFeignClient;
    private final PaymentFeignClient paymentFeignClient;
    private final NotificationFeignClient notificationFeignClient;
    private final ShipmentFeignClient shipmentFeignClient;
    private final StreamBridge streamBridge;


    @Override
    public OrderResponseDto getOrderById(Long id, String correlationId) {

        logger.info(
                "Inside Order Service: Fetching order by ID, orderId={}, correlationId={}",
                id,
                correlationId
        );

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> {
                    logger.warn(
                            "Inside Order Service: Order not found, orderId={}, correlationId={}",
                            id,
                            correlationId
                    );

                    return new ResourceNotFoundException(
                            "Order",
                            "orderId",
                            id.toString()
                    );
                });

        logger.info(
                "Inside Order Service: Order fetched successfully, orderId={}, correlationId={}",
                order.getId(),
                correlationId
        );

        return OrderMapper.orderToOrderResponseDtoMapper(order);
    }

    @Override
    public Page<OrderResponseDto> getOrdersByCustomerId(
            Long customerId,
            String correlationId,
            int page,
            int size) {

        logger.info(
                "Inside Order Service: Fetching orders by customer ID, customerId={}, page={}, size={}, correlationId={}",
                customerId,
                page,
                size,
                correlationId
        );

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<Order> orderList = orderRepository.findAllOrderByCustomerId(
                customerId,
                pageable
        );

        logger.info(
                "Inside Order Service: Orders fetched successfully, customerId={}, totalElements={}, totalPages={}, currentPage={}, correlationId={}",
                customerId,
                orderList.getTotalElements(),
                orderList.getTotalPages(),
                orderList.getNumber(),
                correlationId
        );

        return orderList.map(OrderMapper::orderToOrderResponseDtoMapper);
    }


    @Override
    public OrderResponseDto createOrderFromCart(CartCheckOutRequest cartCheckOutRequest, String correlationId, String idempotencyKey) {

        Optional<Order> checkOrderExist = orderRepository.findByIdempotencyKey(idempotencyKey);
        if(checkOrderExist.isPresent()){
            logger.info("Order Already Existed. correlationId={}, orderId={}, orderStatus={}",
                    correlationId,
                    checkOrderExist.get().getId(),
                    checkOrderExist.get().getOrderStatus());

            return OrderMapper.orderToOrderResponseDtoMapper(checkOrderExist.get());
        }

        logger.info("Starting order creation. correlationId={}, cartId={}, customerId={}, shippingAddressId={}",
                correlationId,
                cartCheckOutRequest.cartId(),
                cartCheckOutRequest.customerId(),
                cartCheckOutRequest.shippingAddressId());

        CartResponseDto cart = cartFeignClient.getCart(cartCheckOutRequest.cartId(),correlationId).getBody();

        if(cart != null && cart.getItems().isEmpty()){
            logger.warn("Cart is empty. correlationId={}, cartId={}",
                    correlationId,
                    cartCheckOutRequest.cartId());
            throw new IllegalStateException("Cart is Empty "+cart.getItems());
        }

        logger.debug("Cart fetched successfully. correlationId={}, cartId={}, itemCount={}",
                correlationId,
                cartCheckOutRequest.cartId(),
                cart != null ? cart.getItems().size() : null);

        Boolean isExist = customerFeignClient.checkCustomerExist(cartCheckOutRequest.customerId(),correlationId).getBody();
        logger.debug("Customer validation completed. correlationId={}, customerId={}, exists={}",
                correlationId,
                cartCheckOutRequest.customerId(),
                isExist);
        if(!isExist){
            logger.warn("Customer not found. correlationId={}, customerId={}",
                    correlationId,
                    cartCheckOutRequest.customerId());
            throw  new ResourceNotFoundException("Customer","CustomerId",cartCheckOutRequest.customerId().toString());
        }

        else if(cart!=null && !cart.getCustomerId().equals(cartCheckOutRequest.customerId())){
            logger.warn("Cart customer mismatch. correlationId={}, cartId={}, requestCustomerId={}, cartCustomerId={}",
                    correlationId,
                    cart.getId(),
                    cartCheckOutRequest.customerId(),
                    cart.getCustomerId());
            throw new IllegalStateException("CustomerID does not match with cart's customer's ID");
        }
        if(cart != null && !cart.getCartStatus().equals(CartStatus.ACTIVE)) {
            logger.warn("Cart is not active. correlationId={}, cartId={}, cartStatus={}",
                    correlationId,
                    cart.getId(),
                    cart.getCartStatus());
            throw new ResourceNotActiveException("Cart", "cartId", cartCheckOutRequest.cartId().toString());
        }

        Order order = OrderMapper.cartToOrderMapper(cart,new Order());
        AddressResponseDto address = null;
        try {
            logger.info("Fetching shipping address. correlationId={}, addressId={}, customerId={}",
                    correlationId,
                    cartCheckOutRequest.shippingAddressId(),
                    cartCheckOutRequest.customerId());

            address =
                    customerFeignClient.getAddress(
                            cartCheckOutRequest.shippingAddressId(),correlationId
                    ).getBody();

            logger.debug("Shipping address fetched successfully. correlationId={}, addressId={}, addressCustomerId={}",
                    correlationId,
                    cartCheckOutRequest.shippingAddressId(),
                    address.customerId());

            if(!address.customerId().equals(cartCheckOutRequest.customerId())){
                logger.warn("Address customer mismatch. correlationId={}, addressCustomerId={}, requestCustomerId={}",
                        correlationId,
                        address.customerId(),
                        cartCheckOutRequest.customerId());
                throw new IllegalStateException("CustomerID does not match with Address's customer's ID");
            }

        } catch (FeignException e) {
            logger.error("Failed to fetch shipping address. correlationId={}, addressId={}, status={}, message={}",
                    correlationId,
                    cartCheckOutRequest.shippingAddressId(),
                    e.status(),
                    e.getMessage(),
                    e);

            throw e;
        }


        OrderAddress orderAddress = new OrderAddress();
        orderAddress.setOrder(order);
        order.setShippingAddress(OrderMapper.shippingAddressToOrderAddress(address,orderAddress));

        List<CartItemResponseDto> cartItemList = cart.getItems();
        BigDecimal totalAmount = BigDecimal.valueOf(0);
        List<OrderItem> orderItems = new ArrayList<>();
        try {
            for(CartItemResponseDto cartItem : cartItemList) {
                ProductResponseDto product = cartItem.getProductResponseDto();
                if (product.status().toString().equals(ProductStatus.INACTIVE.toString())) {
                    logger.warn("Product is inactive. correlationId={}, productId={}",
                            correlationId,
                            product.id());
                    throw new ResourceNotActiveException("Product", "productId", product.id().toString());
                }
                OrderItem orderItem = OrderMapper.cartItemToOrderItemMapper(cartItem,new OrderItem(),product);
                orderItems.add(orderItem);
                orderItem.setOrder(order);
                totalAmount = totalAmount.add(product.price().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
            }
        } catch (ResourceNotActiveException e) {
            throw new IllegalStateException("something happened wrong.Please try again", e);
        }

        order.setIdempotencyKey(idempotencyKey);
        order.setOrderItems(orderItems);
        order.setTotalAmount(totalAmount);
        logger.info("Saving order. correlationId={}, customerId={}, totalAmount={}, itemCount={}",
                correlationId,
                cartCheckOutRequest.customerId(),
                totalAmount,
                orderItems.size());

        order = orderRepository.save(order);

        logger.info("Order created successfully in database. correlationId={}, orderId={}, totalAmount={}",
                correlationId,
                order.getId(),
                order.getTotalAmount());

        try {
            logger.info("Sending event for notification for order created. correlationId={}, orderId={}, ",correlationId,order.getId());
            NotificationEvent notificationEvent = new NotificationEvent(
                    cartCheckOutRequest.customerId(),
                    NotificationType.ORDER_CREATED,
                          "POP UP",
                           "Order",
                          "Order is Created Successfully",
                           order.getId().toString()

            );

            var result = sendCommunication(notificationEvent,correlationId, order.getId());

            logger.debug("IS ORDER_CREATED notification sent successfully ?. result={}",
                    result);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
//        notificationFeignClient.createNotification(
//                new CreateNotificationDto(
//                        cartCheckOutRequest.customerId(),
//                        NotificationType.ORDER_CREATED,
//                        "POP UP",
//                        "Order",
//                        "Order is Created Successfully",
//                        order.getId().toString()
//                ));
//        logger.debug("ORDER_CREATED notification sent. correlationId={}, orderId={}",
//                correlationId,
//                order.getId());

        //After Order Saved Process
        List<CartItemResponseDto> reservedItems = new ArrayList<>();
        try {
            for(CartItemResponseDto cartItem : cartItemList) {
                ProductResponseDto product = cartItem.getProductResponseDto();

                logger.debug("Reserving inventory. correlationId={}, productId={}, quantity={}",
                        correlationId,
                        product.id(),
                        cartItem.getQuantity());
                String inventoryReserveKey =
                        "RESERVE_ORDER_" + order.getId() + "_PRODUCT_" + product.id();
                inventoryFeignClient.updateStock(
                        product.id(),
                        inventoryReserveKey,correlationId,
                        true,
                        new UpdateInventoryDto(
                                cartItem.getQuantity(),
                                InventoryOperation.RESERVE,
                                order.getId()
                        ));
                //will be used while compensating
                reservedItems.add(cartItem);

                logger.debug("Inventory reserved. correlationId={}, inventoryReserveKey={}, productId={}, quantity={}",
                        correlationId,
                        inventoryReserveKey,
                        product.id(),
                        cartItem.getQuantity());
            }
            logger.info("Deleting cart items for customerId: {} with correlationId: {}",
                    cartCheckOutRequest.customerId(), correlationId);

            cartFeignClient.deleteCartItems(cartCheckOutRequest.customerId(), correlationId);
        } catch (Exception e) {
            logger.error("Inventory reservation failed. correlationId={}, orderId={}, error={}",
                    correlationId,
                    order.getId(),
                    e.getMessage(),
                    e);

            for(CartItemResponseDto cartItem: reservedItems){
                ProductResponseDto productResponseDto = cartItem.getProductResponseDto();
                String releaseKey = "RELEASE_ORDER_" + order.getId() + "_PRODUCT_" + productResponseDto.id();
                inventoryFeignClient.updateStock(
                        productResponseDto.id(),
                        releaseKey,correlationId,
                        Boolean.TRUE,
                        new UpdateInventoryDto(
                                cartItem.getQuantity(),
                                InventoryOperation.RELEASE,
                                order.getId()
                        ));



            }
            order.setOrderStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
            logger.warn("Order marked as CANCELLED. correlationId={}, orderId={} as Inventory Reservation failed",
                    correlationId,
                    order.getId());
            throw new RuntimeException(e);
        }
//        notificationFeignClient.createNotification(
//                new CreateNotificationDto(
//                        order.getCustomerId(),
//                        NotificationType.PAYMENT_PENDING,
//                        "POP UP",
//                        "Payment",
//                        "Payment Pending",
//                        order.getId().toString()
//                ));
        try {
            logger.info("Sending event for notification for Payment Pending. correlationId={}, orderId={}, ",correlationId,order.getId());
            NotificationEvent notificationEvent = new NotificationEvent(
                    order.getCustomerId(),
                    NotificationType.PAYMENT_PENDING,
                    "POP UP",
                    "Payment",
                    "Payment Pending",
                    order.getId().toString()

            );
            var result = sendCommunication(notificationEvent,correlationId, order.getId());
            logger.debug("IS PAYMENT_PENDING notification sent successfully ?. result={}",
                    result);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        logger.info("Order creation completed successfully. correlationId={}, orderId={}, orderStatus={}",
                correlationId,
                order.getId(),
                order.getOrderStatus());

        return OrderMapper.orderToOrderResponseDtoMapper(order);

    }
    @Override
    public OrderResponseDto createOrderFromBuyNow(
            String idempotencyKey,
            String correlationId,
            BuyNowRequest buyNowRequest) {

        logger.info(
                "Inside Order Service: Creating order using Buy Now, customerId={}, productId={}, quantity={}, idempotencyKey={}, correlationId={}",
                buyNowRequest.customerId(),
                buyNowRequest.productId(),
                buyNowRequest.quantity(),
                idempotencyKey,
                correlationId
        );

        Optional<Order> checkOrderExist =
                orderRepository.findByIdempotencyKey(idempotencyKey);

        if (checkOrderExist.isPresent()) {
            logger.info(
                    "Inside Order Service: Order already exists, orderId={}, orderStatus={}, idempotencyKey={}, correlationId={}",
                    checkOrderExist.get().getId(),
                    checkOrderExist.get().getOrderStatus(),
                    idempotencyKey,
                    correlationId
            );

            return OrderMapper.orderToOrderResponseDtoMapper(
                    checkOrderExist.get()
            );
        }

        Boolean isExist = customerFeignClient
                .checkCustomerExist(buyNowRequest.customerId(),correlationId)
                .getBody();

        if (!Boolean.TRUE.equals(isExist)) {
            logger.warn(
                    "Inside Order Service: Customer not found, customerId={}, correlationId={}",
                    buyNowRequest.customerId(),
                    correlationId
            );

            throw new ResourceNotFoundException(
                    "Customer",
                    "CustomerId",
                    buyNowRequest.customerId().toString()
            );
        }

        Order order = new Order();
        AddressResponseDto address = null;

        try {
            logger.info(
                    "Inside Order Service: Fetching shipping address, addressId={}, customerId={}, correlationId={}",
                    buyNowRequest.shippingAddressId(),
                    buyNowRequest.customerId(),
                    correlationId
            );

            address = customerFeignClient
                    .getAddress(buyNowRequest.shippingAddressId(),correlationId)
                    .getBody();

            if (!address.customerId().equals(buyNowRequest.customerId())) {
                logger.warn(
                        "Inside Order Service: Shipping address customer mismatch, addressId={}, addressCustomerId={}, requestCustomerId={}, correlationId={}",
                        buyNowRequest.shippingAddressId(),
                        address.customerId(),
                        buyNowRequest.customerId(),
                        correlationId
                );

                throw new IllegalStateException(
                        "CustomerID does not match with Address's customer's ID"
                );
            }

            logger.info(
                    "Inside Order Service: Shipping address validated successfully, addressId={}, customerId={}, correlationId={}",
                    buyNowRequest.shippingAddressId(),
                    buyNowRequest.customerId(),
                    correlationId
            );

        } catch (FeignException e) {
            logger.error(
                    "Inside Order Service: Failed to fetch shipping address, addressId={}, status={}, correlationId={}",
                    buyNowRequest.shippingAddressId(),
                    e.status(),
                    correlationId,
                    e
            );

            throw e;
        }

        ProductResponseDto product = null;

        try {
            logger.info(
                    "Inside Order Service: Fetching product details, productId={}, correlationId={}",
                    buyNowRequest.productId(),
                    correlationId
            );

            product = catalogFeignClient
                    .getProductById(buyNowRequest.productId(),correlationId)
                    .getBody();

            if (ProductStatus.INACTIVE.toString()
                    .equals(product.status().toString())) {

                logger.warn(
                        "Inside Order Service: Product is inactive, productId={}, correlationId={}",
                        product.id(),
                        correlationId
                );

                throw new ResourceNotActiveException(
                        "Product",
                        "productId",
                        product.id().toString()
                );
            }

            logger.info(
                    "Inside Order Service: Product fetched and validated successfully, productId={}, productStatus={}, correlationId={}",
                    product.id(),
                    product.status(),
                    correlationId
            );

        } catch (FeignException e) {
            logger.error(
                    "Inside Order Service: Failed to fetch product details, productId={}, status={}, correlationId={}",
                    buyNowRequest.productId(),
                    e.status(),
                    correlationId,
                    e
            );

            throw e;
        }

        OrderAddress orderAddress = new OrderAddress();
        orderAddress.setOrder(order);

        order.setShippingAddress(
                OrderMapper.shippingAddressToOrderAddress(
                        address,
                        orderAddress
                )
        );

        OrderItem orderItem = OrderMapper.buyNowRequestToOrderMapper(
                buyNowRequest,
                new OrderItem(),
                product
        );

        orderItem.setOrder(order);
        order.setTotalAmount(orderItem.getTotalPrice());
        order.setOrderItems(List.of(orderItem));
        order.setCustomerId(buyNowRequest.customerId());
        order.setOrderStatus(OrderStatus.CREATED);
        order.setIdempotencyKey(idempotencyKey);

        order = orderRepository.save(order);

        logger.info(
                "Inside Order Service: Order saved successfully, orderId={}, customerId={}, productId={}, totalAmount={}, orderStatus={}, correlationId={}",
                order.getId(),
                order.getCustomerId(),
                product.id(),
                order.getTotalAmount(),
                order.getOrderStatus(),
                correlationId
        );

        notificationFeignClient.createNotification(
                new CreateNotificationDto(
                        order.getCustomerId(),
                        NotificationType.ORDER_CREATED,
                        "POP UP",
                        "Order",
                        "Order is Created Successfully",
                        order.getId().toString()
                )
        );

        logger.info(
                "Inside Order Service: Order created notification sent successfully, orderId={}, customerId={}, correlationId={}",
                order.getId(),
                order.getCustomerId(),
                correlationId
        );

        try {
            String inventoryReserveKey =
                    "RESERVE_ORDER_" + order.getId()
                            + "_PRODUCT_" + product.id();

            logger.info(
                    "Inside Order Service: Reserving inventory, orderId={}, productId={}, quantity={}, inventoryReserveKey={}, correlationId={}",
                    order.getId(),
                    product.id(),
                    buyNowRequest.quantity(),
                    inventoryReserveKey,
                    correlationId
            );

            inventoryFeignClient.updateStock(
                    product.id(),
                    inventoryReserveKey,
                    correlationId,
                    Boolean.TRUE,
                    new UpdateInventoryDto(
                            buyNowRequest.quantity(),
                            InventoryOperation.RESERVE,
                            order.getId()
                    )
            );

            logger.info(
                    "Inside Order Service: Inventory reserved successfully, orderId={}, productId={}, quantity={}, correlationId={}",
                    order.getId(),
                    product.id(),
                    buyNowRequest.quantity(),
                    correlationId
            );

        } catch (Exception e) {
            logger.error(
                    "Inside Order Service: Inventory reservation failed, marking order as CANCELLED, orderId={}, productId={}, quantity={}, correlationId={}",
                    order.getId(),
                    product.id(),
                    buyNowRequest.quantity(),
                    correlationId,
                    e
            );

            order.setOrderStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);

            logger.warn(
                    "Inside Order Service: Order marked as CANCELLED because inventory reservation failed, orderId={}, correlationId={}",
                    order.getId(),
                    correlationId
            );

            throw new RuntimeException(e);
        }

        notificationFeignClient.createNotification(
                new CreateNotificationDto(
                        order.getCustomerId(),
                        NotificationType.PAYMENT_PENDING,
                        "POP UP",
                        "Payment",
                        "Payment Pending",
                        order.getId().toString()
                )
        );

        logger.info(
                "Inside Order Service: Payment pending notification sent successfully, orderId={}, customerId={}, correlationId={}",
                order.getId(),
                order.getCustomerId(),
                correlationId
        );

        logger.info(
                "Inside Order Service: Buy Now order creation completed successfully, orderId={}, customerId={}, orderStatus={}, correlationId={}",
                order.getId(),
                order.getCustomerId(),
                order.getOrderStatus(),
                correlationId
        );

        return OrderMapper.orderToOrderResponseDtoMapper(order);
    }

    @Deprecated
    @Override
    public OrderResponseDto makeOrderConfirmOrCancel(Long orderId, PaymentResponseDto paymentResponseDto, String idempotencyKey, String correlationId) {

        Optional<Order> checkForIdempotent = orderRepository.findByIdempotencyKey(idempotencyKey);
        if(checkForIdempotent.isPresent()){

            OrderResponseDto orderResponseDto=  OrderMapper.orderToOrderResponseDtoMapper(checkForIdempotent.get());
            logger.info("Order is already available with Given idempotencyKey . correlationId={}, orderId={}, idempotencyKey={}",
                    correlationId,
                    checkForIdempotent.get().getId(),
                    idempotencyKey);

            logger.info("OrderResponseDto: {}",orderResponseDto);
            return orderResponseDto;
        }
        Optional<Order> chekOrder = orderRepository.findById(orderId);
        if(chekOrder.isEmpty()){
            logger.info("Order is not available with Given orderId . correlationId={}, orderId={}",
                    correlationId,
                    orderId);

            if(paymentResponseDto.status().equals(PaymentStatus.SUCCESS)){

                String refundPaymentIdempotencyKey =
                        "PAYMENT_ORDER_" + orderId + "_REFUND_" + paymentResponseDto.paymentId();
                logger.info("Initiating payment refund. correlationId={}, orderId={}, paymentId={},idempotencyKey={}",
                        correlationId,
                        orderId,
                        paymentResponseDto.paymentId(),
                        refundPaymentIdempotencyKey);
                paymentFeignClient.createRefundPayment(
                        paymentResponseDto.paymentId(),
                        paymentResponseDto.orderId(),
                        refundPaymentIdempotencyKey,correlationId);
            }

            throw new ResourceNotFoundException("Order","orderId",orderId.toString());
        }
        Order order = chekOrder.get();
        order.setIdempotencyKey(idempotencyKey);

        if((paymentResponseDto.status().equals(PaymentStatus.SUCCESS)
                && !order.getTotalAmount().equals(paymentResponseDto.amount()))
                || paymentResponseDto.status().equals(PaymentStatus.FAILED)){

            logger.error("Order processing failed. correlationId={}, orderId={}",
                    correlationId,
                    order.getId());
            // cancel order and initiate refund
            logger.info("Inside OrderService: Initiating payment refund if success.correlationId={}, orderId={}, paymentId={},PaymentStatus={}",
                    correlationId,
                    order.getId(),
                    paymentResponseDto.paymentId(),
                    paymentResponseDto.status());

            if(paymentResponseDto.status().equals(PaymentStatus.SUCCESS)){

                String refundPaymentIdempotencyKey =
                        "PAYMENT_ORDER_" + orderId + "_REFUND_" + paymentResponseDto.paymentId();
                logger.info("Inside OrderService: Initiating payment refund. correlationId={}, orderId={}, paymentId={},idempotencyKey={}",
                        correlationId,
                        orderId,
                        paymentResponseDto.paymentId(),
                        refundPaymentIdempotencyKey);

                paymentFeignClient.createRefundPayment(
                        paymentResponseDto.paymentId(),
                        paymentResponseDto.orderId(),
                        refundPaymentIdempotencyKey,correlationId);
            }


            for(OrderItem orderItem:order.getOrderItems()){

                logger.info("Releasing reserved inventory after payment failure. correlationId={}, orderId={}, productId={}, quantity={}",
                        correlationId,
                        order.getId(),
                        orderItem.getProductId(),
                        orderItem.getQuantity());
                String inventoryReserveKey =
                        "RELEASE_ORDER_" + order.getId() + "_PRODUCT_" + orderItem.getProductId();
                inventoryFeignClient.updateStock(
                        orderItem.getProductId(),
                        inventoryReserveKey,correlationId,
                        Boolean.TRUE, new UpdateInventoryDto(
                                orderItem.getQuantity(),
                                InventoryOperation.RELEASE,
                                order.getId()
                        ));
            }
            order.setOrderStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
            logger.error("ORDER_CANCELLED. correlationId={}, orderId={}",
                    correlationId,
                    order.getId());
            logger.debug("Sending ORDER_CANCELLED notification. correlationId={}, orderId={}",
                    correlationId,
                    order.getId());

            notificationFeignClient.createNotification(
                    new CreateNotificationDto(
                            order.getCustomerId(),
                            NotificationType.ORDER_CANCELLED,
                            "POP UP",
                            "Order",
                            "Order Cancelled " ,
                            order.getId().toString()
                    ));

            return OrderMapper.orderToOrderResponseDtoMapper(order);


        }

        order.setOrderStatus(OrderStatus.CONFIRMED);
        orderRepository.save(order);
        notificationFeignClient.createNotification(
                new CreateNotificationDto(
                        order.getCustomerId(),
                        NotificationType.ORDER_CONFIRMED,
                        "POP UP",
                        "Order",
                        "Order Confirmed",
                        order.getId().toString()
                ));

        logger.debug("ORDER_CONFIRMED notification sent. correlationId={}, orderId={}",
                correlationId,
                order.getId());

        try {
            logger.info("Creating shipment. correlationId={}, orderId={}, customerId={}",
                    correlationId,
                    order.getId(),
                    order.getCustomerId());

            String shipmentIdempotencyKey = "SHIPMENT_ORDER_" + order.getId();
            ResponseDto responseDto = shipmentFeignClient.createShipment(
                    shipmentIdempotencyKey,correlationId,
                    new CreateShipmentDto(
                            order.getId(),
                            order.getCustomerId(),
                            AddressMapper.orderAddressToAddressResponseDtoMapper(order.getShippingAddress())
                    )).getBody();

            logger.info("Shipment creation response received. correlationId={}, orderId={}, statusCode={}",
                    correlationId,
                    order.getId(),
                    responseDto != null ? responseDto.statusCode() : null);
            if (responseDto == null) {
                throw new RuntimeException("Payment response is null");
            }

            if (HttpStatus.CREATED.toString().equals(responseDto.statusCode())) {
                cartFeignClient.deleteCartItems(order.getCustomerId(),correlationId);
                logger.info("Cart cleared after successful order confirmation. correlationId={}, customerId={}, orderId={}",
                        correlationId,
                        order.getCustomerId(),
                        order.getId());
            }
            else{
                throw new RuntimeException("Shipment cannot be created");
            }
        }
        catch (ServiceUnavailableException exception){
            logger.error("Shipment service is down. Create Shipment if not created with CreateShipmentDto={}, shipmentIdempotencyKey={}, correlationId={}, error={}",
                    new CreateShipmentDto(
                            order.getId(),
                            order.getCustomerId(),
                            AddressMapper.orderAddressToAddressResponseDtoMapper(order.getShippingAddress())
                    ),
                    "SHIPMENT_ORDER_" + order.getId(),
                    correlationId,
                    exception.getMessage());
            return OrderMapper.orderToOrderResponseDtoMapper(order);
        }
        catch (Exception e) {

            logger.error("Order processing failed. correlationId={}, orderId={}, error={}",
                    correlationId,
                    order.getId(),
                    e.getMessage(),
                    e);
            order.setOrderStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
            logger.warn("Order marked as CANCELLED. correlationId={}, orderId={}",
                    correlationId,
                    order.getId());

            logger.info("Initiating payment refund. correlationId={}, orderId={}, paymentId={}",
                    correlationId,
                    order.getId(),
                    paymentResponseDto.paymentId());

            String refundPaymentIdempotencyKey =
                    "PAYMENT_ORDER_" + order.getId() + "_REFUND_" + paymentResponseDto.paymentId();
            paymentFeignClient.createRefundPayment(
                    paymentResponseDto.paymentId(),
                    paymentResponseDto.orderId(),
                    refundPaymentIdempotencyKey,correlationId);

            logger.info("Payment refund initiated successfully. correlationId={}, orderId={}, paymentId={}",
                    correlationId,
                    order.getId(),
                    paymentResponseDto.paymentId());

            logger.debug("Sending ORDER_CANCELLED notification. correlationId={}, orderId={}",
                    correlationId,
                    order.getId());
            notificationFeignClient.createNotification(
                    new CreateNotificationDto(
                            order.getCustomerId(),
                            NotificationType.ORDER_CANCELLED,
                            "POP UP",
                            "Order",
                            "Order Cancelled " ,
                            order.getId().toString()
                    ));
            for(OrderItem orderItem:order.getOrderItems()){

                logger.info("Releasing reserved inventory after shipment failure. correlationId={}, orderId={}, productId={}, quantity={}",
                        correlationId,
                        order.getId(),
                        orderItem.getProductId(),
                        orderItem.getQuantity());
                String inventoryReserveKey =
                        "RELEASE_ORDER_" + order.getId() + "_PRODUCT_" + orderItem.getProductId();
                inventoryFeignClient.updateStock(
                        orderItem.getProductId(),
                        inventoryReserveKey,correlationId,
                        Boolean.TRUE, new UpdateInventoryDto(
                                orderItem.getQuantity(),
                                InventoryOperation.RELEASE,
                                order.getId()
                        ));
            }
            throw new RuntimeException(
                    "Unable to process order, order creation deleted and inventory is released and if money if deducted it will be refunded within 24 hours",
                    e
            );
        }

        logger.info("Order confirmation completed successfully. correlationId={}, orderId={}, orderStatus={}",
                correlationId,
                order.getId(),
                order.getOrderStatus());

        return OrderMapper.orderToOrderResponseDtoMapper(order);
    }

    @Override
    public void makeOrderTransition(Long orderId, OrderStatus orderStatus, String correlationId) {
        logger.info("CorrelationId: {} - Starting order status transition for orderId: {}, targetStatus: {}",
                correlationId, orderId, orderStatus);

        Order order = orderRepository.findById(orderId).orElseThrow(
                () -> {
                    logger.warn("CorrelationId: {} - Order not found for orderId: {}", correlationId, orderId);
                    return new ResourceNotFoundException("Order", "orderId", orderId.toString());
                }
        );

        OrderStatus currentOrderStatus = order.getOrderStatus();

        logger.info("CorrelationId: {} - Current status of orderId {} is {}",
                correlationId, orderId, currentOrderStatus);

        if (currentOrderStatus == OrderStatus.CREATED) {

            if (orderStatus != OrderStatus.CONFIRMED &&
                    orderStatus != OrderStatus.CANCELLED) {
                logger.warn("CorrelationId: {} - Invalid status transition for orderId {}: {} -> {}",
                        correlationId, orderId, currentOrderStatus, orderStatus);
                throw new IllegalStateException(
                        "Order can only be CONFIRMED or CANCELLED from CREATED"
                );
            }

        } else if (currentOrderStatus == OrderStatus.CONFIRMED) {

            if (orderStatus != OrderStatus.PROCESSING &&
                    orderStatus != OrderStatus.CANCELLED) {
                logger.warn("CorrelationId: {} - Invalid status transition for orderId {}: {} -> {}",
                        correlationId, orderId, currentOrderStatus, orderStatus);
                throw new IllegalStateException(
                        "Order can only be PROCESSING or CANCELLED from CONFIRMED"
                );
            }

        } else if (currentOrderStatus == OrderStatus.PROCESSING) {

            if (orderStatus != OrderStatus.SHIPPED &&
                    orderStatus != OrderStatus.CANCELLED) {
                logger.warn("CorrelationId: {} - Invalid status transition for orderId {}: {} -> {}",
                        correlationId, orderId, currentOrderStatus, orderStatus);
                throw new IllegalStateException(
                        "Order can only be SHIPPED or CANCELLED from PROCESSING"
                );
            }

        } else if (currentOrderStatus == OrderStatus.SHIPPED) {

            if (orderStatus != OrderStatus.DELIVERED) {
                logger.warn("CorrelationId: {} - Invalid status transition for orderId {}: {} -> {}",
                        correlationId, orderId, currentOrderStatus, orderStatus);
                throw new IllegalStateException(
                        "Order can only be DELIVERED from SHIPPED"
                );
            }

        } else if (currentOrderStatus == OrderStatus.DELIVERED) {

            logger.warn("CorrelationId: {} - Cannot change status of delivered orderId {}",
                    correlationId, orderId);
            throw new IllegalStateException(
                    "Delivered order cannot change its status"
            );

        } else if (currentOrderStatus == OrderStatus.CANCELLED) {

            logger.warn("CorrelationId: {} - Cannot change status of cancelled orderId {}",
                    correlationId, orderId);
            throw new IllegalStateException(
                    "Cancelled order cannot change its status"
            );
        }

        order.setOrderStatus(orderStatus);
        orderRepository.save(order);
        try {
            if(orderStatus.equals(OrderStatus.CANCELLED)){
                logger.warn("Order marked as CANCELLED. correlationId={}, orderId={}",
                        correlationId,
                        order.getId());
                Optional<PaymentResponseDto> paymentResponseDto = paymentFeignClient.getPaymentByOrder(orderId,correlationId)
                        .getBody().stream()
                        .filter(
                                paymentResponseDto1 -> paymentResponseDto1.status().equals(PaymentStatus.SUCCESS)
                        ).findFirst();
                if (paymentResponseDto.isPresent()) {
                    logger.info("Initiating payment refund. correlationId={}, orderId={}, paymentId={}",
                            correlationId,
                            order.getId(),
                            paymentResponseDto.get().paymentId());

                    String refundPaymentIdempotencyKey =
                            "PAYMENT_ORDER_" + order.getId() + "_REFUND_" + paymentResponseDto.get().paymentId();
                    paymentFeignClient.createRefundPayment(
                            paymentResponseDto.get().paymentId(),
                            paymentResponseDto.get().orderId(),
                            refundPaymentIdempotencyKey, correlationId);

                    logger.info("Payment refund initiated successfully. correlationId={}, orderId={}, paymentId={}",
                            correlationId,
                            order.getId(),
                            paymentResponseDto.get().paymentId());

                    logger.debug("Sending ORDER_CANCELLED notification. correlationId={}, orderId={}",
                            correlationId,
                            order.getId());
                    notificationFeignClient.createNotification(
                            new CreateNotificationDto(
                                    order.getCustomerId(),
                                    NotificationType.ORDER_CANCELLED,
                                    "POP UP",
                                    "Order",
                                    "Order Cancelled ",
                                    order.getId().toString()
                            ));
                    for (OrderItem orderItem : order.getOrderItems()) {

                        logger.info("Releasing reserved inventory after shipment failure. correlationId={}, orderId={}, productId={}, quantity={}",
                                correlationId,
                                order.getId(),
                                orderItem.getProductId(),
                                orderItem.getQuantity());
                        String inventoryReserveKey =
                                "RELEASE_ORDER_" + order.getId() + "_PRODUCT_" + orderItem.getProductId();
                        inventoryFeignClient.updateStock(
                                orderItem.getProductId(),
                                inventoryReserveKey, correlationId,
                                Boolean.TRUE, new UpdateInventoryDto(
                                        orderItem.getQuantity(),
                                        InventoryOperation.RELEASE,
                                        order.getId()
                                )
                        );
                    }


                }
            }
        } catch (Exception e) {
            order.setOrderStatus(orderStatus);
            orderRepository.save(order);
            throw new RuntimeException(e);
        }

        logger.info("CorrelationId: {} - Order status updated successfully for orderId: {} from {} to {}",
                correlationId, orderId, currentOrderStatus, orderStatus);

        sendOrderNotification(order, orderStatus);

        logger.info("CorrelationId: {} - Order status transition completed for orderId: {}",
                correlationId, orderId);
    }

    @Override
    public void confirmOrder(PaymentSucceededEvent paymentSucceededEvent) {

        Optional<Order> checkForIdempotent = orderRepository.findByIdempotencyKey(paymentSucceededEvent.idempotencyKey());
        if(checkForIdempotent.isPresent()){

            OrderResponseDto orderResponseDto=  OrderMapper.orderToOrderResponseDtoMapper(checkForIdempotent.get());
            logger.info("Order is already available with Given idempotencyKey . correlationId={}, orderId={}, idempotencyKey={}",
                    paymentSucceededEvent.correlationId(),
                    checkForIdempotent.get().getId(),
                    paymentSucceededEvent.idempotencyKey());

            logger.info("OrderResponseDto: {}",orderResponseDto);
            return ;
        }
        Optional<Order> chekOrder = orderRepository.findById(paymentSucceededEvent.orderId());
        if(chekOrder.isEmpty()){
            logger.info("Order is not available with Given orderId. correlationId={}, orderId={}",
                    paymentSucceededEvent.correlationId(),
                    paymentSucceededEvent.orderId());
            

                String refundPaymentIdempotencyKey =
                        "PAYMENT_ORDER_" + paymentSucceededEvent.orderId() + "_REFUND_" + paymentSucceededEvent.paymentId();
                
                logger.info("Initiating payment refund. correlationId={}, orderId={}, paymentId={},idempotencyKey={}",
                        paymentSucceededEvent.correlationId(),
                        paymentSucceededEvent.orderId(),
                        paymentSucceededEvent.paymentId(),
                        refundPaymentIdempotencyKey);
                paymentFeignClient.createRefundPayment(
                        paymentSucceededEvent.paymentId(),
                        paymentSucceededEvent.orderId(),
                        refundPaymentIdempotencyKey,paymentSucceededEvent.correlationId());

            throw new ResourceNotFoundException("Order","orderId",paymentSucceededEvent.orderId().toString());
        }
        Order order = chekOrder.get();
        order.setIdempotencyKey(paymentSucceededEvent.idempotencyKey());

        if(!order.getTotalAmount().equals(paymentSucceededEvent.amount())){

            logger.error("Order processing failed. correlationId={}, orderId={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId());
            // cancel order and initiate refund
            logger.info("Inside OrderService: Initiating payment refund if success.correlationId={}, orderId={}, paymentId={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId(),
                    paymentSucceededEvent.paymentId());


                String refundPaymentIdempotencyKey =
                        "PAYMENT_ORDER_" + paymentSucceededEvent.orderId() + "_REFUND_" + paymentSucceededEvent.paymentId();
                logger.info("Inside OrderService: Initiating payment refund. correlationId={}, orderId={}, paymentId={},idempotencyKey={}",
                        paymentSucceededEvent.correlationId(),
                        paymentSucceededEvent.orderId(),
                        paymentSucceededEvent.paymentId(),
                        refundPaymentIdempotencyKey);

                paymentFeignClient.createRefundPayment(
                        paymentSucceededEvent.paymentId(),
                        paymentSucceededEvent.orderId(),
                        refundPaymentIdempotencyKey,paymentSucceededEvent.correlationId());


            for(OrderItem orderItem:order.getOrderItems()){

                logger.info("Releasing reserved inventory after payment failure. correlationId={}, orderId={}, productId={}, quantity={}",
                        paymentSucceededEvent.correlationId(),
                        order.getId(),
                        orderItem.getProductId(),
                        orderItem.getQuantity());
                String inventoryReserveKey =
                        "RELEASE_ORDER_" + order.getId() + "_PRODUCT_" + orderItem.getProductId();
                inventoryFeignClient.updateStock(
                        orderItem.getProductId(),
                        inventoryReserveKey,paymentSucceededEvent.correlationId(),
                        Boolean.TRUE, new UpdateInventoryDto(
                                orderItem.getQuantity(),
                                InventoryOperation.RELEASE,
                                order.getId()
                        ));
            }
            order.setOrderStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
            logger.error("ORDER_CANCELLED. correlationId={}, orderId={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId());
            logger.debug("Sending ORDER_CANCELLED notification. correlationId={}, orderId={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId());

            try {
                logger.info("Sending event for notification for order created. correlationId={}, orderId={}, ",paymentSucceededEvent.correlationId(),order.getId());
                NotificationEvent notificationEvent = new NotificationEvent(
                        paymentSucceededEvent.customerId(),
                        NotificationType.ORDER_CANCELLED,
                        "POP UP",
                        "Order",
                        "Order Cancelled",
                        order.getId().toString()

                );
                var result = sendCommunication(notificationEvent,paymentSucceededEvent.correlationId(), order.getId());

                logger.debug("IS ORDER_CREATED notification sent successfully ?. result={}",
                        result);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }

            return ;


        }

        order.setOrderStatus(OrderStatus.CONFIRMED);
        orderRepository.save(order);

        try {
            logger.info("Sending event for notification for order created. correlationId={}, orderId={}, ",paymentSucceededEvent.correlationId(),order.getId());
            NotificationEvent notificationEvent = new NotificationEvent(
                    paymentSucceededEvent.customerId(),
                    NotificationType.ORDER_CONFIRMED,
                    "POP UP",
                    "Order",
                    "Order is Confirmed Successfully",
                    order.getId().toString()

            );
            var result = sendCommunication(notificationEvent,paymentSucceededEvent.correlationId(), order.getId());

            logger.debug("IS ORDER_CREATED notification sent successfully ?. result={}",
                    result);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        logger.debug("ORDER_CONFIRMED notification sent. correlationId={}, orderId={}",
                paymentSucceededEvent.correlationId(),
                order.getId());

        try {
            logger.info("Creating shipment. correlationId={}, orderId={}, customerId={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId(),
                    order.getCustomerId());

            String shipmentIdempotencyKey = "SHIPMENT_ORDER_" + order.getId();
            ResponseDto responseDto = shipmentFeignClient.createShipment(
                    shipmentIdempotencyKey,paymentSucceededEvent.correlationId(),
                    new CreateShipmentDto(
                            order.getId(),
                            order.getCustomerId(),
                            AddressMapper.orderAddressToAddressResponseDtoMapper(order.getShippingAddress())
                    )).getBody();

            logger.info("Shipment creation response received. correlationId={}, orderId={}, statusCode={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId(),
                    responseDto != null ? responseDto.statusCode() : null);
            if (responseDto == null) {
                throw new RuntimeException("Payment response is null");
            }

            if (HttpStatus.CREATED.toString().equals(responseDto.statusCode())) {
                cartFeignClient.deleteCartItems(order.getCustomerId(),paymentSucceededEvent.correlationId());
                logger.info("Cart cleared after successful order confirmation. correlationId={}, customerId={}, orderId={}",
                        paymentSucceededEvent.correlationId(),
                        order.getCustomerId(),
                        order.getId());
            }
            else{
                throw new RuntimeException("Shipment cannot be created");
            }
        }
        catch (ServiceUnavailableException exception){
            logger.error("Shipment service is down. Create Shipment if not created with CreateShipmentDto={}, shipmentIdempotencyKey={}, correlationId={}, error={}",
                    new CreateShipmentDto(
                            order.getId(),
                            order.getCustomerId(),
                            AddressMapper.orderAddressToAddressResponseDtoMapper(order.getShippingAddress())
                    ),
                    "SHIPMENT_ORDER_" + order.getId(),
                    paymentSucceededEvent.correlationId(),
                    exception.getMessage());}
        catch (Exception e) {

            logger.error("Order processing failed. correlationId={}, orderId={}, error={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId(),
                    e.getMessage(),
                    e);
            order.setOrderStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
            logger.warn("Order marked as CANCELLED. correlationId={}, orderId={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId());

            logger.info("Initiating payment refund. correlationId={}, orderId={}, paymentId={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId(),
                    paymentSucceededEvent.paymentId());

            String refundPaymentIdempotencyKey =
                    "PAYMENT_ORDER_" + order.getId() + "_REFUND_" + paymentSucceededEvent.paymentId();
            paymentFeignClient.createRefundPayment(
                    paymentSucceededEvent.paymentId(),
                    paymentSucceededEvent.orderId(),
                    refundPaymentIdempotencyKey,paymentSucceededEvent.correlationId());

            logger.info("Payment refund initiated successfully. correlationId={}, orderId={}, paymentId={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId(),
                    paymentSucceededEvent.paymentId());

            logger.debug("Sending ORDER_CANCELLED notification. correlationId={}, orderId={}",
                    paymentSucceededEvent.correlationId(),
                    order.getId());
            try {
                logger.info("Sending event for notification for order created. correlationId={}, orderId={}, ",paymentSucceededEvent.correlationId(),order.getId());
                NotificationEvent notificationEvent = new NotificationEvent(
                        paymentSucceededEvent.customerId(),
                        NotificationType.ORDER_CANCELLED,
                        "POP UP",
                        "Order",
                        "Order is Cancelled",
                        order.getId().toString()

                );
                var result = sendCommunication(notificationEvent,paymentSucceededEvent.correlationId(), order.getId());

                logger.debug("IS ORDER_CREATED notification sent successfully ?. result={}",
                        result);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
            for(OrderItem orderItem:order.getOrderItems()){

                logger.info("Releasing reserved inventory after shipment failure. correlationId={}, orderId={}, productId={}, quantity={}",
                        paymentSucceededEvent.correlationId(),
                        order.getId(),
                        orderItem.getProductId(),
                        orderItem.getQuantity());
                String inventoryReserveKey =
                        "RELEASE_ORDER_" + order.getId() + "_PRODUCT_" + orderItem.getProductId();
                inventoryFeignClient.updateStock(
                        orderItem.getProductId(),
                        inventoryReserveKey,paymentSucceededEvent.correlationId(),
                        Boolean.TRUE, new UpdateInventoryDto(
                                orderItem.getQuantity(),
                                InventoryOperation.RELEASE,
                                order.getId()
                        ));
            }
            throw new RuntimeException(
                    "Unable to process order, order creation deleted and inventory is released and if money if deducted it will be refunded within 24 hours",
                    e
            );
        }

        logger.info("Order confirmation completed successfully. correlationId={}, orderId={}, orderStatus={}",
                paymentSucceededEvent.correlationId(),
                order.getId(),
                order.getOrderStatus());
        
    }

    private void sendOrderNotification(Order order, OrderStatus orderStatus) {

        logger.info(
                "Inside Order Service: Sending order notification, orderId={}, customerId={}, orderStatus={}",
                order.getId(),
                order.getCustomerId(),
                orderStatus
        );

        NotificationType notificationType = switch (orderStatus) {

            case CONFIRMED -> NotificationType.ORDER_CONFIRMED;
            case PROCESSING -> NotificationType.ORDER_PROCESSING;
            case SHIPPED -> NotificationType.ORDER_SHIPPED;
            case DELIVERED -> NotificationType.ORDER_DELIVERED;
            case CANCELLED -> NotificationType.ORDER_CANCELLED;

            default -> null;
        };

        if (notificationType == null) {
            logger.warn(
                    "Inside Order Service: No notification type configured for order status, orderId={}, orderStatus={}",
                    order.getId(),
                    orderStatus
            );
            return;
        }

        notificationFeignClient.createNotification(
                new CreateNotificationDto(
                        order.getCustomerId(),
                        notificationType,
                        "SMS",
                        "Order",
                        "Order state transition",
                        order.getId().toString()
                )
        );

        logger.info(
                "Inside Order Service: Order notification sent successfully, orderId={}, customerId={}, notificationType={}, orderStatus={}",
                order.getId(),
                order.getCustomerId(),
                notificationType,
                orderStatus
        );
    }

    @Override
    public Boolean checkOrder(Long orderId, String correlationId) {

        logger.info(
                "Inside Order Service: Checking order status, orderId={}, correlationId={}",
                orderId,
                correlationId
        );

        Optional<Order> order = orderRepository.findById(orderId);

        if (order.isPresent()
                && order.get().getOrderStatus().equals(OrderStatus.CONFIRMED)) {

            logger.info(
                    "Inside Order Service: Order exists and is CONFIRMED, orderId={}, correlationId={}",
                    orderId,
                    correlationId
            );

            return Boolean.TRUE;
        } else {
            logger.info(
                    "Inside Order Service: Order not found or not CONFIRMED, orderId={}, correlationId={}",
                    orderId,
                    correlationId
            );

            return Boolean.FALSE;
        }
    }
    private  boolean sendCommunication(NotificationEvent event, String correlationId, Long orderId){

        logger.debug("ORDER_CREATED notification sending. correlationId={}, orderId={}",
                correlationId,
                orderId);
        Message<NotificationEvent> message =
                MessageBuilder
                        .withPayload(event)
                        .setHeader(
                                KafkaHeaders.KEY,
                                orderId.toString()
                        )
                        .build();
        return streamBridge.send("notification-out-0",message);

    }
}
