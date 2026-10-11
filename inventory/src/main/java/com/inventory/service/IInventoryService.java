package com.inventory.service;


import com.inventory.dto.inventory.CreateInventoryDto;
import com.inventory.dto.inventory.InventoryResponseDto;
import com.inventory.dto.inventory.UpdateInventoryDto;

import java.util.List;

public interface IInventoryService {

    /***
     *
     * @param inventoryDto
     * @param idempotencyKey
     * @param correlationId
     */
    void createInventory(CreateInventoryDto inventoryDto,String idempotencyKey,String correlationId);

    /***
     *
     * @param productId
     * @return -- it return the inventory based on product Id
     */
    InventoryResponseDto getInventory(Long productId,String correlationId);

    /***
     *
     *
     * @param productId
     * @param idempotencyKey
     * @param correlationId
     * @param callFromOrder
     * @param updateInventoryDto
     * @return -- it return the updated inventory response object
     */
    InventoryResponseDto updateInventory(Long productId,String idempotencyKey,String correlationId,Boolean callFromOrder, UpdateInventoryDto updateInventoryDto);

    /**
     *
     * @param productId
     * @param lowStockThreshold
     * @param correlationId
     * @return ; it returns the updated inventory response object
     */
    InventoryResponseDto updateInventoryLowStockThreshold(Long productId,int lowStockThreshold,String correlationId);

    /**
     *
     * @param createInventoryDtoList
     * @param correlationId
     * @return - it returns list inventories response object
     */
    List<InventoryResponseDto> createBulkInventories(List<CreateInventoryDto> createInventoryDtoList,String correlationId);
}
