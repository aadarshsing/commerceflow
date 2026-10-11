package com.inventory.service.implementation;

import com.inventory.dto.inventory.CreateInventoryDto;
import com.inventory.dto.inventory.InventoryResponseDto;
import com.inventory.dto.inventory.UpdateInventoryDto;
import com.inventory.enitity.Inventory;
import com.inventory.enitity.InventoryOperations;
import com.inventory.enitity.enums.InventoryOperation;
import com.inventory.enitity.enums.InventoryStatus;
import com.inventory.exception.DuplicateResourceException;
import com.inventory.exception.ResourceNotAvailableException;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.mapper.InventoryMapper;
import com.inventory.mapper.InventoryOperationMapper;
import com.inventory.repository.InventoryOperationsRepository;
import com.inventory.repository.InventoryRepository;
import com.inventory.service.IInventoryService;
import com.inventory.service.client.ProductFeignClient;
import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class InventoryServiceImpl implements IInventoryService {
    private final Logger logger = LoggerFactory.getLogger(InventoryServiceImpl.class);
    private final InventoryRepository inventoryRepository;
    private final InventoryOperationsRepository inventoryOperationsRepository;

    @Override
    public void createInventory(CreateInventoryDto inventoryDto, String idempotencyKey, String correlationId) {
        logger.info(
                "Inside Inventory Service: Creating inventory, productId={}, idempotencyKey={}, correlationId={}",
                inventoryDto.productId(),
                idempotencyKey,
                correlationId
        );

        Optional<Inventory> inventory = inventoryRepository.findByProductId(inventoryDto.productId());
        if(inventory.isPresent()){
            logger.warn(
                    "Inside Inventory Service: Inventory already exists for product, productId={}, inventoryId={}, correlationId={}",
                    inventoryDto.productId(),
                    inventory.get().getId(),
                    correlationId
            );
            throw new DuplicateResourceException("Inventory already exist for given product \n" +
                    "you can add stock");
        }
//        ProductResponseDto productResponseDto = productFeignClient.getProductById(inventoryDto.productId()).getBody();
//        if(productResponseDto == null){
//            throw  new ResourceNotFoundException("Product","ProductId",inventoryDto.productId().toString());
//        }
//        if(productResponseDto.status().equals(ProductStatus.INACTIVE)){
//            throw new ResourceNotActiveException("Product","productId",inventoryDto.productId().toString());
//        }
        Inventory inventory1 = InventoryMapper.createDtoToInventoryMapper(new Inventory(),inventoryDto);
        inventoryRepository.save(inventory1);
        logger.info(
                "Inside Inventory Service: Inventory created successfully, inventoryId={}, productId={}, correlationId={}",
                inventory1.getId(),
                inventoryDto.productId(),
                correlationId
        );
    }

    @Override
    public InventoryResponseDto getInventory(Long productId,String correlationId) {
        logger.info(
                "Inside Inventory Service: Fetching inventory, productId={}, correlationId={}",
                productId,
                correlationId
        );

        Optional<Inventory> inventory = inventoryRepository.findByProductId(productId);

        if (inventory.isEmpty()) {
            logger.warn(
                    "Inside Inventory Service: Inventory not found, productId={}, correlationId={}",
                    productId,
                    correlationId
            );

            throw new ResourceNotFoundException(
                    "Inventory",
                    "productId",
                    productId.toString()
            );
        }

        InventoryResponseDto inventoryResponseDto =
                InventoryMapper.inventoryToResponseDtoMapper(inventory.get());

        logger.info(
                "Inside Inventory Service: Inventory fetched successfully, inventoryId={}, productId={}, availableQuantity={}, correlationId={}",
                inventory.get().getId(),
                productId,
                inventory.get().getAvailableQuantity(),
                correlationId
        );

        return inventoryResponseDto;
    }

    @Transactional
    @Override
    public InventoryResponseDto updateInventory(Long productId, String idempotencyKey, String correlationId, Boolean callFromOrder, UpdateInventoryDto updateInventoryDto) {
        logger.info(
                "Inside Inventory Service: Updating inventory, productId={}, operation={}, quantity={}, callFromOrder={}, correlationId={}",
                productId,
                updateInventoryDto.operation(),
                updateInventoryDto.quantity(),
                callFromOrder,
                correlationId
        );
        Inventory inventory = inventoryRepository.findByProductId(productId).orElseThrow(
                () -> {
                    logger.warn(
                            "Inside Inventory Service: Inventory not found for update, productId={}, correlationId={}",
                            productId,
                            correlationId
                    );
                    return new ResourceNotFoundException("Inventory", "productId", productId.toString());
                }
        );
        Optional<InventoryOperations> inventoryOperations = inventoryOperationsRepository.findByIdempotencyKey(idempotencyKey);
        if (inventoryOperations.isPresent()) {
            logger.info(
                    "Inside Inventory Service: Duplicate idempotency key detected, returning current inventory, productId={}, idempotencyKey={}, correlationId={}",
                    productId,
                    idempotencyKey,
                    correlationId
            );
             return InventoryMapper.inventoryToResponseDtoMapper(inventory);
        }
        int availableQuantity = inventory.getAvailableQuantity();
        int requestedQuantity = updateInventoryDto.quantity();
        if (updateInventoryDto.operation().equals(InventoryOperation.ADD)) {
            availableQuantity += requestedQuantity;
            inventory.setAvailableQuantity(availableQuantity);
            if (availableQuantity > inventory.getLowStockThreshold()) {
                inventory.setInventoryStatus(InventoryStatus.ACTIVE);
            } else if (availableQuantity > 0) {
                inventory.setInventoryStatus(InventoryStatus.LOW_STOCK);
            }
        } else if (updateInventoryDto.operation().equals(InventoryOperation.REMOVE)) {
            if (availableQuantity < requestedQuantity) {
                logger.warn(
                        "Inside Inventory Service: Insufficient inventory for removal, productId={}, requestedQuantity={}, availableQuantity={}, correlationId={}",
                        productId,
                        requestedQuantity,
                        availableQuantity,
                        correlationId
                );
                throw new ResourceNotAvailableException("Inventory", "Quantity", String.valueOf(availableQuantity));
            }
            availableQuantity -= requestedQuantity;
            inventory.setAvailableQuantity(availableQuantity);
            if (availableQuantity <= inventory.getLowStockThreshold() && availableQuantity > 0) {
                inventory.setInventoryStatus(InventoryStatus.LOW_STOCK);
            } else if (availableQuantity == 0) {
                inventory.setInventoryStatus(InventoryStatus.SOLDOUT);
            }
        } else if (updateInventoryDto.operation().equals(InventoryOperation.RESERVE)) {
            if (availableQuantity < requestedQuantity) {
                logger.warn(
                        "Inside Inventory Service: Insufficient inventory for reservation, productId={}, requestedQuantity={}, availableQuantity={}, correlationId={}",
                        productId,
                        requestedQuantity,
                        availableQuantity,
                        correlationId
                );
                throw new ResourceNotAvailableException("Inventory", "Quantity", String.valueOf(availableQuantity));
            }
            availableQuantity -= requestedQuantity;
            inventory.setAvailableQuantity(availableQuantity);
            inventory.setReservedQuantity(requestedQuantity+ inventory.getReservedQuantity());
            if (availableQuantity <= inventory.getLowStockThreshold() && availableQuantity > 0) {
                inventory.setInventoryStatus(InventoryStatus.LOW_STOCK);
            } else if (availableQuantity == 0) {
                inventory.setInventoryStatus(InventoryStatus.SOLDOUT);
            }
        } else if (updateInventoryDto.operation().equals(InventoryOperation.RELEASE)) {
            availableQuantity += requestedQuantity;
            if (requestedQuantity > inventory.getReservedQuantity()) {
                logger.warn(
                        "Inside Inventory Service: Insufficient reserved quantity for release, productId={}, requestedQuantity={}, reservedQuantity={}, correlationId={}",
                        productId,
                        requestedQuantity,
                        inventory.getReservedQuantity(),
                        correlationId
                );
                throw new ResourceNotAvailableException("Inventory", "ReserveQuantity", String.valueOf(inventory.getReservedQuantity()));
            }
            int reserveQuantity = inventory.getReservedQuantity() - requestedQuantity;
            inventory.setAvailableQuantity(availableQuantity);
            inventory.setReservedQuantity(reserveQuantity);
            if (availableQuantity > inventory.getLowStockThreshold()) {
                inventory.setInventoryStatus(InventoryStatus.ACTIVE);
            } else if (availableQuantity <= inventory.getLowStockThreshold() && availableQuantity > 0) {
                inventory.setInventoryStatus(InventoryStatus.LOW_STOCK);
            }
        }
        else if (updateInventoryDto.operation().equals(InventoryOperation.REMOVE_RESERVED)) {

            if (updateInventoryDto.quantity() > inventory.getReservedQuantity()) {
                logger.warn(
                        "Inside Inventory Service: Insufficient reserved quantity for removal, productId={}, requestedQuantity={}, reservedQuantity={}, correlationId={}",
                        productId,
                        requestedQuantity,
                        inventory.getReservedQuantity(),
                        correlationId
                );

                throw new ResourceNotAvailableException(
                        "Inventory",
                        "ReserveQuantity",
                        String.valueOf(inventory.getReservedQuantity())
                );
            }

            int reservedQuantity =
                    inventory.getReservedQuantity() - requestedQuantity;

            inventory.setReservedQuantity(reservedQuantity);
        }
        if(Boolean.TRUE.equals(callFromOrder)){
            InventoryOperations inventoryOperationsToSave = InventoryOperationMapper.updateInventoryDtoToInventoryOperation(updateInventoryDto, new InventoryOperations());
            inventoryOperationsToSave.setProductId(productId);
            inventoryOperationsToSave.setIdempotencyKey(idempotencyKey);
            inventoryOperationsRepository.save(inventoryOperationsToSave);
        }
        inventory = inventoryRepository.save(inventory);
        logger.info(
                "Inside Inventory Service: Inventory updated successfully, productId={}, operation={}, availableQuantity={}, reservedQuantity={}, inventoryStatus={}, correlationId={}",
                productId,
                updateInventoryDto.operation(),
                inventory.getAvailableQuantity(),
                inventory.getReservedQuantity(),
                inventory.getInventoryStatus(),
                correlationId
        );
        return InventoryMapper.inventoryToResponseDtoMapper(inventory);


    }

    @Override
    public InventoryResponseDto updateInventoryLowStockThreshold(
            Long productId,
            int lowStockThreshold,
            String correlationId) {

        logger.info(
                "Inside Inventory Service: Updating low stock threshold, productId={}, lowStockThreshold={}, correlationId={}",
                productId,
                lowStockThreshold,
                correlationId
        );

        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> {
                    logger.warn(
                            "Inside Inventory Service: Inventory not found for low stock threshold update, productId={}, correlationId={}",
                            productId,
                            correlationId
                    );

                    return new ResourceNotFoundException(
                            "Inventory",
                            "productId",
                            productId.toString()
                    );
                });

        inventory.setLowStockThreshold(lowStockThreshold);
        inventory = inventoryRepository.save(inventory);

        logger.info(
                "Inside Inventory Service: Low stock threshold updated successfully, productId={}, inventoryId={}, lowStockThreshold={}, availableQuantity={}, inventoryStatus={}, correlationId={}",
                productId,
                inventory.getId(),
                inventory.getLowStockThreshold(),
                inventory.getAvailableQuantity(),
                inventory.getInventoryStatus(),
                correlationId
        );

        return InventoryMapper.inventoryToResponseDtoMapper(inventory);
    }

    @Transactional
    @Override
    public List<InventoryResponseDto> createBulkInventories(
            List<CreateInventoryDto> createInventoryDtoList,
            String correlationId) {

        logger.info(
                "Inside Inventory Service: Creating bulk inventories, requestCount={}, correlationId={}",
                createInventoryDtoList.size(),
                correlationId
        );

        List<Inventory> inventories = createInventoryDtoList.stream()
                .map(request -> {
                    Optional<Inventory> inventory =
                            inventoryRepository.findByProductId(request.productId());

                    if (inventory.isPresent()) {
                        logger.warn(
                                "Inside Inventory Service: Inventory already exists for product, productId={}, correlationId={}",
                                request.productId(),
                                correlationId
                        );

                        throw new DuplicateResourceException(
                                "Inventory already exist for given product \n"
                                        + "you can add stock"
                        );
                    }

                    return InventoryMapper.createDtoToInventoryMapper(
                            new Inventory(),
                            request
                    );
                })
                .toList();

        List<InventoryResponseDto> inventoryResponseDtos =
                inventoryRepository.saveAll(inventories)
                        .stream()
                        .map(InventoryMapper::inventoryToResponseDtoMapper)
                        .toList();

        logger.info(
                "Inside Inventory Service: Bulk inventories created successfully, createdCount={}, correlationId={}",
                inventoryResponseDtos.size(),
                correlationId
        );

        return inventoryResponseDtos;
    }


}
