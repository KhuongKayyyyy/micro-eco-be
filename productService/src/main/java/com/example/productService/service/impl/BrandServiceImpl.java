package com.example.productService.service.impl;

import com.example.productService.dto.brand.BrandRequest;
import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.exceptions.ProductCategoryNotFoundException;
import com.example.productService.entity.Brand;
import com.example.productService.entity.Product;
import com.example.productService.exceptions.BrandAlreadyExistException;
import com.example.productService.mapper.BrandMapper;
import com.example.productService.repository.BrandRepository;
import com.example.productService.repository.ProductCategoryRepository;
import com.example.productService.repository.ProductRepository;
import com.example.productService.service.BrandService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;


import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class BrandServiceImpl implements BrandService {
    private final BrandRepository repository;
    private final ProductRepository productRepository;
    private final ProductCategoryRepository productCategoryRepository;
    private final MongoTemplate mongoTemplate;


    @Override
    public BrandResponse create(BrandRequest request) {
        if (repository.existsByName(request.getName())) {
            throw new BrandAlreadyExistException(request.getName());
        }
        Brand entity = BrandMapper.toEntity(request);
        return BrandMapper.toResponse(repository.save(entity));
    }

    @Override
    public List<BrandResponse> findAll() {
        return repository.findAll()
                .stream()
                .map(BrandMapper::toResponse)
                .toList();
    }

    @Override
    public BrandResponse findById(String id) {
        Brand entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Brand not found"));
        return BrandMapper.toResponse(entity);
    }

    @Override
    public List<BrandResponse> findByCategoryId(String categoryId) {
        if (!productCategoryRepository.existsById(categoryId)) {
            throw new ProductCategoryNotFoundException(categoryId);
        }

        // Brands that actually have products in this (sub)category ...
        List<String> brandIds = new java.util.ArrayList<>(mongoTemplate
                .query(Product.class)
                .distinct("brandId")
                .matching(Query.query(new Criteria().orOperator(
                        Criteria.where("categoryId").is(categoryId),
                        Criteria.where("subCategoryIds").is(categoryId))))
                .as(String.class)
                .all());

        // ... plus brands explicitly tagged with this category
        mongoTemplate.find(Query.query(Criteria.where("categoryIds").is(categoryId)), Brand.class)
                .forEach(b -> { if (!brandIds.contains(b.getId())) brandIds.add(b.getId()); });

        return repository.findAllById(brandIds)
                .stream()
                .map(BrandMapper::toResponse)
                .toList();
    }
    @Override
    public BrandResponse update(String id, BrandRequest request) {
        Brand entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Brand not found"));

        BrandMapper.updateEntity(entity, request);

        return BrandMapper.toResponse(repository.save(entity));
    }

    @Override
    public void delete(String id) {

    }
}
