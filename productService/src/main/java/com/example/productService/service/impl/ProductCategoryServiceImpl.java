package com.example.productService.service.impl;

import com.example.productService.dto.product_category.ProductCategoryRequest;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.entity.ProductCategory;
import com.example.productService.mapper.ProductCategoryMapper;
import com.example.productService.repository.ProductCategoryRepository;
import com.example.productService.service.ProductCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductCategoryServiceImpl implements ProductCategoryService {
    private final ProductCategoryRepository repository;

    @Override
    public ProductCategoryResponse create(ProductCategoryRequest request) {

        if (request.getParentId() != null) {
            repository.findById(request.getParentId())
                    .orElseThrow(() -> new RuntimeException("Parent category not found"));
        }

        ProductCategory entity = ProductCategoryMapper.toEntity(request);
        return ProductCategoryMapper.toResponse(repository.save(entity));
    }


    @Override
    public List<ProductCategoryResponse> getAll() {
        return repository.findAll()
                .stream()
                .map(ProductCategoryMapper::toResponse)
                .toList();
    }

    @Override
    public List<ProductCategoryResponse> findByParentId(String parentId) {

        // check that the parent exists
        if (parentId != null) {
            repository.findById(parentId)
                    .orElseThrow(() -> new RuntimeException("Parent category not found"));
        }

        return repository.findByParentId(parentId)
                .stream()
                .map(ProductCategoryMapper::toResponse)
                .toList();
    }

    @Override
    public List<ProductCategoryResponse> findByParentIdIsNull() {
        return repository.findByParentId(null)
                .stream()
                .map(ProductCategoryMapper::toResponse)
                .toList();
    }

    @Override
    public ProductCategoryResponse getById(String id) {
        ProductCategory entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Category not found"));
        return ProductCategoryMapper.toResponse(entity);
    }

    @Override
    public ProductCategoryResponse update(String id, ProductCategoryRequest request) {
        ProductCategory entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Category not found"));

        ProductCategoryMapper.updateEntity(entity, request);

        return ProductCategoryMapper.toResponse(repository.save(entity));
    }


    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }
}
