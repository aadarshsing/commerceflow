package com.catalog.category.controller;


import com.catalog.category.dto.CategoryResponseDto;
import com.catalog.category.dto.CreateCategoryRequestDto;
import com.catalog.category.dto.UpdateCategoryRequest;
import com.catalog.category.service.IcategoryService;
import com.catalog.product.dto.product.ResponseDto;
import jakarta.validation.Valid;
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
public class CategoryController {

    @Autowired
    IcategoryService icategoryService;

    @PostMapping("/category")
    ResponseEntity<CategoryResponseDto> createCategory(@RequestBody CreateCategoryRequestDto categoryRequestDto,
                                               @RequestHeader("Idempotency-Key") String idempotencyKey,
                                               @RequestHeader("commerceflow-correlation-id") String correlationId){
        CategoryResponseDto categoryResponseDto = icategoryService.createCategory(categoryRequestDto,idempotencyKey,correlationId);
        return new ResponseEntity<>(
                categoryResponseDto,
                HttpStatus.CREATED
        );
    }

    @GetMapping("/category")
    ResponseEntity<CategoryResponseDto> getCategory(@NotNull(message = "id cannot be null")
                                                    @Positive(message = "id must be a positive number") @RequestParam  Long id,
                                                    @RequestHeader("commerceflow-correlation-id") String correlationId){
        CategoryResponseDto categoryResponseDto = icategoryService.getCategory(id,correlationId);
        return ResponseEntity.ok(categoryResponseDto);
    }

    @GetMapping("/category/child")
    ResponseEntity<List<CategoryResponseDto>> getChildCategories(@NotNull(message = "id cannot be null")
                                                                 @Positive(message = "id must be a positive number") @RequestParam Long id,
                                                                 @RequestHeader("commerceflow-correlation-id") String correlationId){

        List<CategoryResponseDto> categoryResponseDtos = icategoryService.getAllChildCategories(id,correlationId);
        return  ResponseEntity.ok(categoryResponseDtos);
    }

    @PutMapping("/category")
    ResponseEntity<CategoryResponseDto> updateCategory(@Valid @RequestBody UpdateCategoryRequest updateCategoryRequest, @NotNull(message = "id cannot be null")
    @Positive(message = "id must be a positive number") @RequestParam Long id,
                                                       @RequestHeader("commerceflow-correlation-id") String correlationId){
        CategoryResponseDto categoryResponseDto = icategoryService.updateCategory(updateCategoryRequest,id,correlationId);
        return ResponseEntity.ok(categoryResponseDto);
    }

    @DeleteMapping("/category")
    ResponseEntity<ResponseDto> deleteCategory(@NotNull(message = "id cannot be null")
                                               @Positive(message = "id must be a positive number") @RequestParam Long id,
                                               @RequestHeader("commerceflow-correlation-id") String correlationId){
        boolean isDeleted = icategoryService.deleteCategory(id,correlationId);
        if(isDeleted){
            return ResponseEntity.ok(
                    new ResponseDto(
                            HttpStatus.OK.toString(),
                            "category is deleted successfully"
                    )
            );
        }
        return new ResponseEntity<>(
                new ResponseDto(
                        HttpStatus.INTERNAL_SERVER_ERROR.toString(),
                        "category is not deleted due to some issue"
                ),
                HttpStatus.INTERNAL_SERVER_ERROR
        );
    }

}
