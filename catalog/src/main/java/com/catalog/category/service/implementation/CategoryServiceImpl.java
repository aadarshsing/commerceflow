package com.catalog.category.service.implementation;

import com.catalog.category.dto.CategoryResponseDto;
import com.catalog.category.dto.CreateCategoryRequestDto;
import com.catalog.category.dto.UpdateCategoryRequest;
import com.catalog.category.entity.Category;
import com.catalog.category.entity.enums.CategoryStatus;
import com.catalog.category.mapper.CategoryMapper;
import com.catalog.category.repository.CategoryRepository;
import com.catalog.category.service.IcategoryService;
import com.catalog.exception.ResourceNotActiveException;
import com.catalog.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;


@Service
public class CategoryServiceImpl implements IcategoryService {

    Logger logger = LoggerFactory.getLogger(CategoryServiceImpl.class);
    @Autowired
    CategoryRepository categoryRepository;

    @Override
    public CategoryResponseDto createCategory(CreateCategoryRequestDto categoryRequestDto, String idempotencyKey, String correlationId) {
        logger.info(
                "Inside Category Service: Creating category, categoryName={}, parentCategoryId={}, correlationId={}",
                categoryRequestDto.name(),
                categoryRequestDto.parentCategoryId(),
                correlationId
        );


        Optional<Category> checkForIdempotent = categoryRepository.findByIdempotencyKey(idempotencyKey);
        if (checkForIdempotent.isPresent()){
            logger.info(
                    "Inside Category Service: Idempotent request detected, categoryId={}, correlationId={}",
                    checkForIdempotent.get().getId(),
                    correlationId
            );
            return CategoryMapper.categoryToDto(checkForIdempotent.get());
        }
        if(categoryRequestDto.parentCategoryId() == null) {
            Category category = CategoryMapper.dtoToCreateCategory(new Category(), categoryRequestDto);
            category.setParentCategory(null);
            categoryRepository.save(category);
            logger.info(
                    "Inside Category Service: Root category created successfully, categoryId={}, categoryName={}, correlationId={}",
                    category.getId(),
                    category.getName(),
                    correlationId
            );
            return CategoryMapper.categoryToDto(category);
        }
        else{
            Optional<Category> parentCategory = categoryRepository.findById(categoryRequestDto.parentCategoryId());
            if(parentCategory.isEmpty()){
                logger.warn(
                        "Inside Category Service: Parent category not found, parentCategoryId={}, correlationId={}",
                        categoryRequestDto.parentCategoryId(),
                        correlationId
                );

                throw new ResourceNotFoundException(
                        "Parentcategory",
                        "ParentCategoryId",
                        categoryRequestDto.parentCategoryId().toString()
                );
            }
            else if(!parentCategory.get().getStatus().equals(CategoryStatus.ACTIVE)){
                logger.warn(
                        "Inside Category Service: Parent category is not active, parentCategoryId={}, correlationId={}",
                        parentCategory.get().getId(),
                        correlationId
                );
                throw  new ResourceNotActiveException("Category","categoryId",parentCategory.get().getId().toString()
                );
            }
            else{
                Category category = CategoryMapper.dtoToCreateCategory(new Category(),categoryRequestDto);
                category.setParentCategory(parentCategory.get());
                categoryRepository.save(category);
                logger.info(
                        "Inside Category Service: Child category created successfully, categoryId={}, categoryName={}, parentCategoryId={}, correlationId={}",
                        category.getId(),
                        category.getName(),
                        parentCategory.get().getId(),
                        correlationId
                );
                return CategoryMapper.categoryToDto(category);
            }
        }

    }

    @Override
    public CategoryResponseDto getCategory(Long id, String correlationId) {
        logger.info(
                "Inside Category Service: Fetching category, categoryId={}, correlationId={}",
                id,
                correlationId
        );
        Optional<Category> category = categoryRepository.findById(id);
        if(category.isEmpty()){
            logger.warn(
                    "Inside Category Service: Category not found, categoryId={}, correlationId={}",
                    id,
                    correlationId
            );

            throw new ResourceNotFoundException(
                    "Category",
                    "CategoryId",
                    id.toString()
            );
        }
        logger.info(
                "Inside Category Service: Category fetched successfully, categoryId={}, categoryName={}, correlationId={}",
                category.get().getId(),
                category.get().getName(),
                correlationId
        );
        return CategoryMapper.categoryToDto(category.get());
    }

    @Override
    public List<CategoryResponseDto> getAllChildCategories(Long id, String correlationId) {
        logger.info(
                "Inside Category Service: Fetching child categories, categoryId={}, correlationId={}",
                id,
                correlationId
        );
        Optional<Category> category = categoryRepository.findById(id);
        if(category.isEmpty()){
            logger.warn(
                    "Inside Category Service: Category not found while fetching child categories, categoryId={}, correlationId={}",
                    id,
                    correlationId
            );
            throw new ResourceNotFoundException(
                    "Category",
                    "CategoryId",
                    id.toString()
            );
        }
        List<Category> subCategories= category.get().getSubCategories();
        logger.info(
                "Inside Category Service: Child categories fetched successfully, categoryId={}, childCategoryCount={}, correlationId={}",
                id,
                subCategories.size(),
                correlationId
        );
        return subCategories.stream()
                .map(CategoryMapper::categoryToDto)
                .toList();
    }

    @Override
    public CategoryResponseDto updateCategory(UpdateCategoryRequest categoryRequest, Long id, String correlationId) {
        logger.info(
                "Inside Category Service: Updating category, categoryId={}, correlationId={}",
                id,
                correlationId
        );
        Optional<Category> category = categoryRepository.findById(id);
        if(category.isEmpty()){
            logger.warn(
                    "Inside Category Service: Category not found for update, categoryId={}, correlationId={}",
                    id,
                    correlationId
            );
            throw new ResourceNotFoundException(
                    "Category",
                    "CategoryId",
                    id.toString()
            );
        }
//        Optional<Category> parentCategory = categoryRepository.findById(categoryRequest.parentCategoryId());
//        if(parentCategory.isEmpty()){
//            throw new ResourceNotFoundException(
//                    "Parentcategory",
//                    "ParentCategoryId",
//                    categoryRequest.parentCategoryId().toString()
//            );
//        }
//        else if(!parentCategory.get().getStatus().equals("ACTIVE")){
//            throw  new CategoryNotActiveException(
//                    "Parent category is not Active"
//            );
//        }
        Category categoryToUpdate = CategoryMapper.dtoToUpdateCategory(category.get(), categoryRequest);
        categoryRepository.save(categoryToUpdate);
        logger.info(
                "Inside Category Service: Category updated successfully, categoryId={}, categoryName={}, correlationId={}",
                categoryToUpdate.getId(),
                categoryToUpdate.getName(),
                correlationId
        );
        return CategoryMapper.categoryToDto(categoryToUpdate);
    }

    @Override
    public boolean deleteCategory(Long id, String correlationId) {

        logger.info(
                "Inside Category Service: Deleting category, categoryId={}, correlationId={}",
                id,
                correlationId
        );
       Optional<Category> category = categoryRepository.findById(id);
        if(category.isEmpty()){
            logger.warn(
                    "Inside Category Service: Category not found for deletion, categoryId={}, correlationId={}",
                    id,
                    correlationId
            );
            throw new ResourceNotFoundException(
                    "Category",
                    "CategoryId",
                    id.toString()
            );
        }
        else if(category.get().getSubCategories().isEmpty()){
            logger.warn(
                    "Inside Category Service: Category cannot be deleted because it has child categories, categoryId={}, childCategoryCount={}, correlationId={}",
                    id,
                    category.get().getSubCategories().size(),
                    correlationId
            );

            return false;
        }
        categoryRepository.deleteById(category.get().getId());
        logger.info(
                "Inside Category Service: Category deleted successfully, categoryId={}, correlationId={}",
                id,
                correlationId
        );
        return true;
    }
}
