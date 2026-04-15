package com.example.productService.service.impl;

import com.example.productService.dto.product.ProductCreateResponse;
import com.example.productService.dto.product.ProductFilterRequest;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.bson.Document;
import org.bson.types.Decimal128;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductRepository repository;
    private final BrandRepository brandRepository;
    private final ProductCategoryRepository productCategoryRepository;
    private final MongoTemplate mongoTemplate;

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
    public Long getHighestPrice(String brandId, String categoryId) {
        List<AggregationOperation> operations = new ArrayList<>();

        List<Criteria> filters = new ArrayList<>();
        if (StringUtils.hasText(brandId)) {
            filters.add(Criteria.where("brandId").is(brandId));
        }
        if (StringUtils.hasText(categoryId)) {
            filters.add(Criteria.where("categoryId").is(categoryId));
        }

        if (!filters.isEmpty()) {
            operations.add(Aggregation.match(new Criteria().andOperator(filters.toArray(Criteria[]::new))));
        }

        operations.add(Aggregation.group().max("price").as("maxPrice"));

        Document result = mongoTemplate.aggregate(
                        Aggregation.newAggregation(operations),
                        Product.class,
                        Document.class
                )
                .getUniqueMappedResult();

        if (result == null) {
            return 0L;
        }

        Object maxPrice = result.get("maxPrice");
        return toLong(maxPrice);
    }

    @Override
    public Page<ProductSummaryResponse> search(ProductFilterRequest req) {
        Pageable pageable = PageRequest.of(req.getPage(), req.getSize());

        Query query = new Query();

        if (StringUtils.hasText(req.getCategoryId())) {
            query.addCriteria(Criteria.where("categoryId").is(req.getCategoryId()));
        }

        if (StringUtils.hasText(req.getBrandId())) {
            query.addCriteria(Criteria.where("brandId").is(req.getBrandId()));
        }

        if (req.getMinPrice() != null || req.getMaxPrice() != null) {
            Criteria priceCriteria = Criteria.where("price");

            if (req.getMinPrice() != null) {
                priceCriteria = priceCriteria.gte(req.getMinPrice());
            }

            if (req.getMaxPrice() != null) {
                priceCriteria = priceCriteria.lte(req.getMaxPrice());
            }

            query.addCriteria(priceCriteria);
        }

        long total = mongoTemplate.count(query, Product.class);

        query.with(pageable);

        List<ProductSummaryResponse> result = mongoTemplate.find(query, Product.class)
                .stream()
                .map(ProductMapper::toSummaryResponse)
                .toList();

        return new PageImpl<>(result, pageable, total);
    }

    private Long toLong(Object value) {
        if (value == null) {
            return 0L;
        }

        if (value instanceof Long longValue) {
            return longValue;
        }

        if (value instanceof Integer intValue) {
            return intValue.longValue();
        }

        if (value instanceof Double doubleValue) {
            return doubleValue.longValue();
        }

        if (value instanceof Decimal128 decimal128) {
            return decimal128.bigDecimalValue().longValue();
        }

        if (value instanceof Number number) {
            return number.longValue();
        }

        return Long.parseLong(value.toString());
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

