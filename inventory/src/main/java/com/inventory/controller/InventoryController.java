package com.inventory.controller;



import com.inventory.dto.inventory.CreateInventoryDto;
import com.inventory.dto.inventory.InventoryResponseDto;
import com.inventory.dto.ResponseDto;
import com.inventory.dto.inventory.UpdateInventoryDto;
import com.inventory.service.IInventoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(path = "/api",produces = {MediaType.APPLICATION_JSON_VALUE})
@Validated
public class InventoryController {

    @Autowired
    IInventoryService inventoryService;

    @PostMapping("inventory")
    ResponseEntity<ResponseDto> createInventory(
            @Valid @RequestBody CreateInventoryDto createInventoryDto,
            @RequestHeader("Idempotency-key") String idempotencyKey,
            @RequestHeader("commerceflow-correlation-id") String correlationId){
        inventoryService.createInventory(createInventoryDto,idempotencyKey,correlationId);
        return  new ResponseEntity<>(
                new ResponseDto(
                        HttpStatus.CREATED.toString(),
                        "Inventory is created Successfully"
                ),
                HttpStatus.CREATED
        );
    }

    @GetMapping("/inventories/{productId}")
    ResponseEntity<InventoryResponseDto> getInventory(
            @NotNull(message = "productId cannot be null")
            @Positive(message = "productId must be greater than 0")
            @PathVariable Long productId,
            @RequestHeader("commerceflow-correlation-id") String correlationId){
        InventoryResponseDto inventoryResponseDto = inventoryService.getInventory(productId,correlationId);
        return  ResponseEntity.ok(inventoryResponseDto);
    }

    @PutMapping("/inventories/{productId}/stock")
    ResponseEntity<InventoryResponseDto> updateStock(
            @NotNull(message = "productId cannot be null")
            @Positive(message = "productId must be greater than 0")
            @PathVariable Long productId,
            @NotBlank(message = "idempotencyKey cannot be null,empty or Blank")
            @RequestParam String idempotencyKey,
            @RequestHeader("commerceflow-correlation-id") String correlationId,
            @NotNull(message = "callFromOrder cannot be null")
            @RequestParam Boolean callFromOrder,
            @Valid @RequestBody UpdateInventoryDto updateInventoryDto){
        InventoryResponseDto inventoryResponseDto = inventoryService.updateInventory(productId,idempotencyKey,correlationId, callFromOrder, updateInventoryDto);
        return ResponseEntity.ok(inventoryResponseDto);
    }

    @PutMapping("/inventories/{productId}/lowStockThreshold")
    ResponseEntity<InventoryResponseDto> updateLowStockThreshold(
            @NotNull(message = "productId cannot be null")
            @Positive(message = "productId must be greater than 0")
            @PathVariable Long productId,
            @Min(
                    value = 1,
                    message = "Quantity must be greater than 0"
            )
            @RequestParam int lowStockThreshold,
            @RequestHeader("commerceflow-correlation-id") String correlationId){
        InventoryResponseDto inventoryResponseDto = inventoryService.updateInventoryLowStockThreshold(productId,lowStockThreshold,correlationId);
        return  ResponseEntity.ok(inventoryResponseDto);
    }

    @PostMapping("/inventories/bulk")
    ResponseEntity<List<InventoryResponseDto>> createBulkInventories(
            @Valid @RequestBody List<CreateInventoryDto> createInventoryDtoList,
            @RequestHeader("commerceflow-correlation-id") String correlationId){

        List<InventoryResponseDto> inventoryResponseDtos = inventoryService.createBulkInventories(createInventoryDtoList,correlationId);
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryResponseDtos);
    }

}
