package com.catalog.category.service;


import com.catalog.category.dto.CategoryResponseDto;
import com.catalog.category.dto.CreateCategoryRequestDto;
import com.catalog.category.dto.UpdateCategoryRequest;

import java.util.List;

public interface IcategoryService {

    /**
     *
     * @param categoryRequestDto
     * @param idempotencyKey
     * @param correlationId
     * @return
     */
    CategoryResponseDto createCategory(CreateCategoryRequestDto categoryRequestDto,String idempotencyKey,String correlationId);

    /**
     * @param id
     * @param correlationId
     * @return -- it returns the category
     */
    CategoryResponseDto getCategory(Long id,String correlationId);

    /**
     *
     * @param id
     * @param correlationId
     * @return -- it return the list of all active child category of given id of parent category
     */
    List<CategoryResponseDto> getAllChildCategories(Long id,String correlationId);

    /**
     *
     * @param categoryRequest
     * @param correlationId
     * @return -- it return the updated categoryDTO
     */
    CategoryResponseDto updateCategory(UpdateCategoryRequest categoryRequest, Long id,String correlationId);

    /**
     *
     * @param id
     * @param correlationId
     * @return -- it return true or false based on whether the category is deleted or not
     */
    boolean deleteCategory(Long id,String correlationId);
}
