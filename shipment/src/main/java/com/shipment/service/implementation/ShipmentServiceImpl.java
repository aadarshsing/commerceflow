package com.shipment.service.implementation;

import com.shipment.dto.CreateShipmentDto;
import com.shipment.dto.ResponseDto;
import com.shipment.dto.ShipmentResponseDto;
import com.shipment.entity.Shipment;
import com.shipment.entity.ShippingAddress;
import com.shipment.entity.enums.ShipmentStatus;
import com.shipment.exception.ResourceNotFoundException;
import com.shipment.mapper.ShipmentMapper;
import com.shipment.repository.ShipmentRepository;
import com.shipment.service.IshipmentService;
import com.shipment.client.CustomerFeignClient;
import com.shipment.client.InventoryFeignClient;
import com.shipment.client.NotificationFeignClient;
import com.shipment.client.OrderFeignClient;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.commerceflow.dto.inventory.InventoryResponseDto;
import org.commerceflow.dto.inventory.UpdateInventoryDto;
import org.commerceflow.dto.notification.CreateNotificationDto;
import org.commerceflow.dto.order.OrderItemResponseDto;
import org.commerceflow.dto.order.OrderResponseDto;
import org.commerceflow.enums.inventory.InventoryOperation;
import org.commerceflow.enums.notification.NotificationType;
import org.commerceflow.enums.order.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ShipmentServiceImpl implements IshipmentService {

    private static final Logger logger = LoggerFactory.getLogger(ShipmentServiceImpl.class);

    private final CustomerFeignClient customerFeignClient;
    private final OrderFeignClient orderFeignClient;
    private final NotificationFeignClient notificationFeignClient;
    private final ShipmentRepository shipmentRepository;
    private final InventoryFeignClient inventoryFeignClient;

    @Override
    public ResponseDto createShipment(CreateShipmentDto createShipmentDto, String shipmentIdempotencyKey, String correlationId) {

        logger.info("CorrelationId: {} - Inside Shipment Service: createShipment for orderId: {}, customerId: {}",
                correlationId, createShipmentDto.orderId(), createShipmentDto.customerId());

        Boolean isExist = customerFeignClient.checkCustomerExist(createShipmentDto.customerId(), correlationId).getBody();

        if (Boolean.FALSE.equals(isExist)) {
            logger.warn("CorrelationId: {} - Inside Shipment Service: Customer not found for customerId: {}",
                    correlationId, createShipmentDto.customerId());
            throw new ResourceNotFoundException("Customer", "customerId", createShipmentDto.customerId().toString());
        }

        logger.info("CorrelationId: {} - Inside Shipment Service: Customer existence validated for customerId: {}",
                correlationId, createShipmentDto.customerId());

        isExist = orderFeignClient.checkOrder(createShipmentDto.orderId(), correlationId).getBody();

        if (Boolean.FALSE.equals(isExist)) {
            logger.warn("CorrelationId: {} - Inside Shipment Service: Order not found for orderId: {}",
                    correlationId, createShipmentDto.orderId());
            throw new ResourceNotFoundException("Order", "orderId", createShipmentDto.orderId().toString());
        }

        logger.info("CorrelationId: {} - Inside Shipment Service: Order existence validated for orderId: {}",
                correlationId, createShipmentDto.orderId());

        Optional<Shipment> checkShipment = shipmentRepository.findByOrderId(createShipmentDto.orderId());

        if (checkShipment.isPresent()) {
            logger.info("CorrelationId: {} - Inside Shipment Service: Shipment already exists for orderId: {}, shipmentId: {}",
                    correlationId, createShipmentDto.orderId(), checkShipment.get().getId());
            return new ResponseDto(
                    HttpStatus.CREATED.toString(),
                    checkShipment.get().getId().toString());
        }

        Optional<Shipment> optionalShipment = shipmentRepository.findByIdempotencyKey(shipmentIdempotencyKey);

        if (optionalShipment.isPresent()) {
            logger.info("CorrelationId: {} - Inside Shipment Service: Shipment already exists for idempotency key, shipmentId: {}",
                    correlationId, optionalShipment.get().getId());
            return new ResponseDto(
                    HttpStatus.CREATED.toString(),
                    optionalShipment.get().getId().toString()
            );
        }

        Shipment shipment = ShipmentMapper.createShipmentDtoToShipmentMapper(new Shipment(), createShipmentDto);
        ShippingAddress shippingAddress = ShipmentMapper.orderAddressToShippingAddressMapper(new ShippingAddress(), createShipmentDto.shippingAddress());
        shippingAddress.setShipment(shipment);
        shipment.setShippingAddress(shippingAddress);
        shipment.setIdempotencyKey(shipmentIdempotencyKey);

        shipmentRepository.save(shipment);

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment created successfully for orderId: {}, shipmentId: {}",
                correlationId, createShipmentDto.orderId(), shipment.getId());

        notificationFeignClient.createNotification(
                new CreateNotificationDto(
                        createShipmentDto.customerId(),
                        NotificationType.SHIPMENT_CREATED,
                        "POP UP",
                        "Order",
                        "Shipment Created Successfully",
                        createShipmentDto.orderId().toString()
                )
        );

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment creation notification sent for orderId: {}, customerId: {}",
                correlationId, createShipmentDto.orderId(), createShipmentDto.customerId());

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment creation completed successfully for orderId: {}, shipmentId: {}",
                correlationId, createShipmentDto.orderId(), shipment.getId());

        return new ResponseDto(
                HttpStatus.CREATED.toString(),
                shipment.getId().toString()
        );
    }

    @Override
    public ShipmentResponseDto getShipment(Long shipmentId, String correlationId) {

        logger.info("CorrelationId: {} - Inside Shipment Service: getShipment for shipmentId: {}",
                correlationId, shipmentId);

        Shipment shipment = shipmentRepository.findById(shipmentId).orElseThrow(
                () -> {
                    logger.warn("CorrelationId: {} - Inside Shipment Service: Shipment not found for shipmentId: {}",
                            correlationId, shipmentId);
                    return new ResourceNotFoundException(
                            "Shipment",
                            "shipmentId",
                            shipmentId.toString()
                    );
                }
        );

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment retrieved successfully for shipmentId: {}",
                correlationId, shipmentId);

        return ShipmentMapper.shipmentToShipmentResponseDtoMapper(shipment);
    }

    @Override
    public ShipmentResponseDto getShipmentByCustomer(Long customerId, String correlationId) {

        logger.info("CorrelationId: {} - Inside Shipment Service: getShipmentByCustomer for customerId: {}",
                correlationId, customerId);

        Shipment shipment = shipmentRepository.findByCustomerId(customerId).orElseThrow(
                () -> {
                    logger.warn("CorrelationId: {} - Inside Shipment Service: Shipment not found for customerId: {}",
                            correlationId, customerId);
                    return new ResourceNotFoundException(
                            "Shipment",
                            "customerId",
                            customerId.toString()
                    );
                }
        );

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment retrieved successfully for customerId: {}, shipmentId: {}",
                correlationId, customerId, shipment.getId());

        return ShipmentMapper.shipmentToShipmentResponseDtoMapper(shipment);
    }

    @Override
    public ShipmentResponseDto getShipmentByOrder(Long orderId, String correlationId) {

        logger.info("CorrelationId: {} - Inside Shipment Service: getShipmentByOrder for orderId: {}",
                correlationId, orderId);

        Shipment shipment = shipmentRepository.findByOrderId(orderId).orElseThrow(
                () -> {
                    logger.warn("CorrelationId: {} - Inside Shipment Service: Shipment not found for orderId: {}",
                            correlationId, orderId);
                    return new ResourceNotFoundException(
                            "Shipment",
                            "orderId",
                            orderId.toString()
                    );
                }
        );

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment retrieved successfully for orderId: {}, shipmentId: {}",
                correlationId, orderId, shipment.getId());

        return ShipmentMapper.shipmentToShipmentResponseDtoMapper(shipment);
    }

    @Override
    @Transactional
    public ShipmentResponseDto updateShipmentStatus(ShipmentStatus status, Long shipmentId, String correlationId) {

        logger.info("CorrelationId: {} - Inside Shipment Service: updateShipmentStatus for shipmentId: {}, newStatus: {}",
                correlationId, shipmentId, status);

        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> {
                    logger.warn("CorrelationId: {} - Inside Shipment Service: Shipment not found for shipmentId: {}",
                            correlationId, shipmentId);
                    return new ResourceNotFoundException(
                            "Shipment",
                            "shipmentId",
                            shipmentId.toString()
                    );
                });

        ShipmentStatus currentStatus = shipment.getStatus();

        logger.info("CorrelationId: {} - Inside Shipment Service: Current shipment status for shipmentId: {} is {}",
                correlationId, shipmentId, currentStatus);

        boolean validTransition = false;
        OrderStatus orderStatus = null;

        if (currentStatus == ShipmentStatus.CREATED
                && status == ShipmentStatus.PACKED) {

            validTransition = true;
            orderStatus = OrderStatus.PROCESSING;

        } else if (currentStatus == ShipmentStatus.PACKED
                && status == ShipmentStatus.SHIPPED) {

            validTransition = true;
            orderStatus = OrderStatus.SHIPPED;

        } else if (currentStatus == ShipmentStatus.SHIPPED
                && status == ShipmentStatus.IN_TRANSIT) {

            validTransition = true;

        } else if (currentStatus == ShipmentStatus.IN_TRANSIT
                && status == ShipmentStatus.OUT_FOR_DELIVERY) {

            validTransition = true;

        } else if (currentStatus == ShipmentStatus.OUT_FOR_DELIVERY
                && status == ShipmentStatus.DELIVERED) {

            validTransition = true;
            orderStatus = OrderStatus.DELIVERED;

        } else if (status == ShipmentStatus.CANCELLED
                && currentStatus != ShipmentStatus.DELIVERED
                && currentStatus != ShipmentStatus.CANCELLED) {

            validTransition = true;
            orderStatus = OrderStatus.CANCELLED;
        }

        if (!validTransition) {
            logger.warn("CorrelationId: {} - Inside Shipment Service: Invalid shipment status transition for shipmentId: {} from {} to {}",
                    correlationId, shipmentId, currentStatus, status);

            throw new IllegalStateException(
                    "Invalid shipment status transition from "
                            + currentStatus + " to " + status
            );
        }

        logger.info("CorrelationId: {} - Inside Shipment Service: Valid shipment status transition for shipmentId: {} from {} to {}",
                correlationId, shipmentId, currentStatus, status);

        shipment.setStatus(status);

        if (status == ShipmentStatus.SHIPPED) {
            shipment.setShippedAt(Instant.now());

            logger.info("CorrelationId: {} - Inside Shipment Service: Shipment marked as SHIPPED for shipmentId: {}",
                    correlationId, shipmentId);
        }

        if (status == ShipmentStatus.DELIVERED) {

            // remove inventory release items
            logger.info("CorrelationId: {} - Inside Shipment Service: Fetching order details to remove reserved inventory for delivered shipmentId: {}, orderId: {}",
                    correlationId, shipment.getId(), shipment.getOrderId());

            OrderResponseDto orderResponseDto = orderFeignClient.getOrder(shipment.getOrderId(), correlationId).getBody();

            for (OrderItemResponseDto orderItem : orderResponseDto.orderItems()) {
                Long productId = orderItem.productId();

                logger.info("Removing reserved inventory after product delivered. correlationId={}, orderId={}, shipmentId={}, productId={}",
                        correlationId,
                        orderResponseDto.id(),
                        shipment.getId(),
                        productId);

                String inventoryReserveKey =
                        "REMOVING_RESERVED_Product_FOR_DELIVERED_ORDER" + orderResponseDto.id() + "_PRODUCT_" + productId;

                callInventoryService(
                        productId,
                        inventoryReserveKey, correlationId,
                        Boolean.TRUE, new UpdateInventoryDto(
                                orderItem.quantity(),
                                InventoryOperation.REMOVE_RESERVED,
                                orderResponseDto.id()
                        ));
            }

            shipment.setDeliveredAt(Instant.now());

            logger.info("Order delivered. correlationId={}, orderId={}, shipmentId={}",
                    correlationId,
                    orderResponseDto.id(),
                    shipment.getId());
        }

        Shipment savedShipment = shipmentRepository.save(shipment);


        if (orderStatus != null) {
            logger.info("CorrelationId: {} - Inside Shipment Service: Updating order status for orderId: {}, status: {}",
                    correlationId, shipment.getOrderId(), orderStatus);
            try {
                orderFeignClient.updateOrderStatus(
                        shipment.getOrderId(),
                        orderStatus,
                        correlationId
                );

                logger.info("CorrelationId: {} - Inside Shipment Service: Order status updated successfully for orderId: {}, status: {}",
                        correlationId, shipment.getOrderId(), orderStatus);

            } catch (Exception e) {
                logger.error("CorrelationId: {} - Inside Shipment Service: Failed to update order status for orderId: {}, status: {}",
                        correlationId, shipment.getOrderId(), orderStatus, e);
                throw new RuntimeException(e);
            }
        }

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment status updated successfully for shipmentId: {}, status: {}",
                correlationId, savedShipment.getId(), savedShipment.getStatus());

        sendShipmentNotification(savedShipment);

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment notification sent for shipmentId: {}",
                correlationId, savedShipment.getId());

        return ShipmentMapper.shipmentToShipmentResponseDtoMapper(savedShipment);
    }

    @Override
    public ShipmentResponseDto cancelShipment(Long shipmentId, String correlationId) {

        logger.info("CorrelationId: {} - Inside Shipment Service: cancelShipment for shipmentId: {}",
                correlationId, shipmentId);

        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> {
                    logger.warn("CorrelationId: {} - Inside Shipment Service: Shipment not found for shipmentId: {}",
                            correlationId, shipmentId);
                    return new ResourceNotFoundException(
                            "Shipment",
                            "shipmentId",
                            shipmentId.toString()
                    );
                });

        ShipmentStatus currentStatus = shipment.getStatus();

        logger.info("CorrelationId: {} - Inside Shipment Service: Current shipment status for shipmentId: {} is {}",
                correlationId, shipmentId, currentStatus);

        if (currentStatus == ShipmentStatus.CREATED) {

            shipment.setStatus(ShipmentStatus.CANCELLED);

        } else if (currentStatus == ShipmentStatus.PACKED) {

            shipment.setStatus(ShipmentStatus.CANCELLED);

        } else if (currentStatus == ShipmentStatus.SHIPPED) {

            shipment.setStatus(ShipmentStatus.CANCELLED);

        } else if (currentStatus == ShipmentStatus.IN_TRANSIT) {

            shipment.setStatus(ShipmentStatus.CANCELLED);

        } else if (currentStatus == ShipmentStatus.OUT_FOR_DELIVERY) {

            logger.warn("CorrelationId: {} - Inside Shipment Service: Cannot cancel shipmentId: {} because it is already out for delivery",
                    correlationId, shipmentId);

            throw new IllegalStateException(
                    "Shipment cannot be cancelled because it is already out for delivery"
            );

        } else if (currentStatus == ShipmentStatus.DELIVERED) {

            logger.warn("CorrelationId: {} - Inside Shipment Service: Cannot cancel shipmentId: {} because it has already been delivered",
                    correlationId, shipmentId);

            throw new IllegalStateException(
                    "Shipment cannot be cancelled because it has already been delivered"
            );

        } else if (currentStatus == ShipmentStatus.CANCELLED) {

            logger.warn("CorrelationId: {} - Inside Shipment Service: Shipment shipmentId: {} is already cancelled",
                    correlationId, shipmentId);

            throw new IllegalStateException(
                    "Shipment is already cancelled"
            );
        }

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment cancellation accepted for shipmentId: {}, previousStatus: {}, newStatus: {}",
                correlationId, shipmentId, currentStatus, shipment.getStatus());

        Shipment savedShipment = shipmentRepository.save(shipment);

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment saved successfully after cancellation for shipmentId: {}",
                correlationId, savedShipment.getId());

        sendShipmentCancellationNotification(savedShipment);

        logger.info("CorrelationId: {} - Inside Shipment Service: Shipment cancellation notification sent for shipmentId: {}",
                correlationId, savedShipment.getId());

        return ShipmentMapper.shipmentToShipmentResponseDtoMapper(savedShipment);
    }

    @Retry(name = "inventoryRetry",fallbackMethod = "InventoryServiceFallBack")
    @Override
    public InventoryResponseDto callInventoryService(Long productId, String idempotencyKey, String correlationId, Boolean callFromOrder, UpdateInventoryDto updateInventoryDto) {
        return inventoryFeignClient.updateStock(
                productId,
                idempotencyKey,
                correlationId,
                callFromOrder,
                updateInventoryDto
        ).getBody();
    }
    public void InventoryServiceFallBack(Long productId, String idempotencyKey, String correlationId, Boolean callFromOrder, UpdateInventoryDto updateInventoryDto,Exception e){
        throw new IllegalStateException(
                "Inventory service call failed after retries for productId: " + productId,
                e
        );
    }

    private void sendShipmentNotification(Shipment shipment) {

        logger.info("Inside Shipment Service: sendShipmentNotification for shipmentId: {}, customerId: {}, status: {}",
                shipment.getId(), shipment.getCustomerId(), shipment.getStatus());

        String message = switch (shipment.getStatus()) {

            case PACKED ->
                    "Your order has been packed.";

            case SHIPPED ->
                    "Your order has been shipped. Tracking number: "
                            + shipment.getTrackingNumber();

            case IN_TRANSIT ->
                    "Your order is currently in transit.";

            case OUT_FOR_DELIVERY ->
                    "Your order is out for delivery.";

            case DELIVERED ->
                    "Your order has been delivered.";

            case CANCELLED ->
                    "Your shipment has been cancelled.";

            default -> null;
        };

        NotificationType notificationType = switch (shipment.getStatus()) {

            case SHIPPED -> NotificationType.SHIPMENT_SHIPPED;

            case DELIVERED -> NotificationType.SHIPMENT_DELIVERED;

            case CANCELLED -> NotificationType.SHIPMENT_CANCELLED;

            default -> null;
        };

        if (message == null || notificationType == null) {
            logger.info("Inside Shipment Service: Skipping shipment notification for shipmentId: {}, status: {} because no notification type or message is configured",
                    shipment.getId(), shipment.getStatus());
            return;
        }

        CreateNotificationDto request = new CreateNotificationDto(
                shipment.getCustomerId(),
                notificationType,
                "SMS",
                "Shipment",
                message,
                shipment.getId().toString()
        );

        logger.info("Inside Shipment Service: Sending shipment notification for shipmentId: {}, customerId: {}, notificationType: {}",
                shipment.getId(), shipment.getCustomerId(), notificationType);

        notificationFeignClient.createNotification(request);

        logger.info("Inside Shipment Service: Shipment notification request sent successfully for shipmentId: {}, notificationType: {}",
                shipment.getId(), notificationType);
    }

    private void sendShipmentCancellationNotification(Shipment shipment) {

        logger.info("Inside Shipment Service: sendShipmentCancellationNotification for shipmentId: {}, customerId: {}, trackingNumber: {}",
                shipment.getId(), shipment.getCustomerId(), shipment.getTrackingNumber());

        CreateNotificationDto request = new CreateNotificationDto(
                shipment.getCustomerId(),
                NotificationType.SHIPMENT_CANCELLED,
                "Your shipment with tracking number "
                        + shipment.getTrackingNumber()
                        + " has been cancelled.",
                "Shipment",
                "Shipment has been cancelled",
                shipment.getId().toString()
        );

        logger.info("Inside Shipment Service: Sending shipment cancellation notification for shipmentId: {}, customerId: {}, notificationType: {}",
                shipment.getId(), shipment.getCustomerId(), NotificationType.SHIPMENT_CANCELLED);

        notificationFeignClient.createNotification(request);

        logger.info("Inside Shipment Service: Shipment cancellation notification request sent successfully for shipmentId: {}",
                shipment.getId());
    }
}
