package com.shipment.service;

import com.shipment.dto.CreateShipmentDto;
import com.shipment.dto.ResponseDto;
import com.shipment.dto.ShipmentResponseDto;
import com.shipment.entity.enums.ShipmentStatus;
import org.commerceflow.dto.inventory.InventoryResponseDto;
import org.commerceflow.dto.inventory.UpdateInventoryDto;

public interface IshipmentService {


    /**
     *
     * @param createShipmentDto
     * @param shipmentIdempotencyKey
     * @return
     */
    ResponseDto createShipment(CreateShipmentDto createShipmentDto, String shipmentIdempotencyKey,String correlationId);

    /**
     *
     * @param shipmentId
     * @param correlationId
     * @return
     */
    ShipmentResponseDto getShipment(Long shipmentId,String correlationId);

    /**
     *
     * @param customerId
     * @param correlationId
     * @return
     */
    ShipmentResponseDto getShipmentByCustomer(Long customerId,String correlationId);

    /**
     *
     * @param orderId
     * @param correlationId
     * @return
     */
    ShipmentResponseDto getShipmentByOrder(Long orderId,String correlationId);

    /**
     *
     * @param status
     * @param shipmentId
     * @param correlationId
     * @return
     */
    ShipmentResponseDto updateShipmentStatus(ShipmentStatus status, Long shipmentId, String correlationId);

    /**
     *
     * @param shipmentId
     * @param correlationId
     * @return
     */
    ShipmentResponseDto cancelShipment(Long shipmentId,String correlationId);

    /**
     *
     * @param productId
     * @param idempotencyKey
     * @param correlationId
     * @param callFromOrder
     * @param updateInventoryDto
     * @return
     */
    InventoryResponseDto callInventoryService(Long productId, String idempotencyKey, String correlationId, Boolean callFromOrder, UpdateInventoryDto updateInventoryDto);


}
