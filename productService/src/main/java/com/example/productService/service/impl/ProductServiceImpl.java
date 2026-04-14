package com.example.productService.service.impl;

import com.example.productService.dto.product.ProductCreateResponse;
import com.example.productService.dto.product.ProductRequest;
import com.example.productService.dto.product.ProductResponse;
import com.example.productService.dto.product.ProductSummaryResponse;
import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.entity.Product;
import com.example.productService.exceptions.BrandNotFoundException;
import com.example.productService.exceptions.ProductCategoryNotFoundException;
import com.example.productService.mapper.BrandMapper;
import com.example.productService.mapper.ProductMapper;
import com.example.productService.mapper.ProductCategoryMapper;
import com.example.productService.repository.BrandRepository;
import com.example.productService.repository.ProductCategoryRepository;
import com.example.productService.repository.ProductRepository;
import com.example.productService.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductRepository repository;
    private final BrandRepository brandRepository;
    private final ProductCategoryRepository productCategoryRepository;

    @Override
    public ProductCreateResponse create(ProductRequest request) {
        validateReferences(request);
        Product entity = ProductMapper.toEntity(request);
        return ProductMapper.toCreateResponse(repository.save(entity));
    }

    @Override
    public List<ProductSummaryResponse> getAll() {
        return repository.findAll()
                .stream()
                .map(ProductMapper::toSummaryResponse)
                .toList();
    }

    @Override
    public ProductResponse getById(String id) {
        Product entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        return toResponse(entity);
    }

    @Override
    public ProductResponse update(String id, ProductRequest request) {
        Product entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        validateReferences(request);
        ProductMapper.updateEntity(entity, request);

        return toResponse(repository.save(entity));
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }

    private void validateReferences(ProductRequest request) {
        if (!brandRepository.existsById(request.getBrandId())) {
            throw new BrandNotFoundException(request.getBrandId());
        }

        if (!productCategoryRepository.existsById(request.getCategoryId())) {
            throw new ProductCategoryNotFoundException(request.getCategoryId());
        }
    }

    private ProductResponse toResponse(Product entity) {
        BrandResponse brand = brandRepository.findById(entity.getBrandId())
                .map(BrandMapper::toResponse)
                .orElseThrow(() -> new BrandNotFoundException(entity.getBrandId()));

        ProductCategoryResponse category = productCategoryRepository.findById(entity.getCategoryId())
                .map(ProductCategoryMapper::toResponse)
                .orElseThrow(() -> new ProductCategoryNotFoundException(entity.getCategoryId()));

        return ProductMapper.toResponse(entity, brand, category);
    }
}

