package com.example.productService.service.impl;

import com.example.productService.client.InventoryClient;
import com.example.productService.client.ReviewClient;
import com.example.productService.client.dto.RatingSummary;
import com.example.productService.client.dto.StockBatchRequest;
import com.example.productService.client.dto.StockBatchResponse;
import com.example.productService.dto.internal.ProductSnapshotResponse;
import com.example.productService.dto.internal.ReindexSearchResponse;
import com.example.productService.util.TextUtils;
import com.example.productService.util.WarrantyParser;
import com.example.shared.exception.ValidationException;
import com.example.productService.dto.product.*;
import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.entity.Brand;
import com.example.productService.entity.Product;
import com.example.productService.entity.ProductCategory;
import com.example.productService.exceptions.BrandNotFoundException;
import com.example.productService.exceptions.ProductCategoryNotFoundException;
import com.example.productService.mapper.BrandMapper;
import com.example.productService.mapper.ProductMapper;
import com.example.productService.mapper.ProductCategoryMapper;
import com.example.productService.repository.BrandRepository;
import com.example.productService.repository.ProductCategoryRepository;
import com.example.productService.repository.ProductRepository;
import com.example.productService.service.ProductService;
import com.example.shared.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.bson.Document;
import org.bson.types.Decimal128;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductRepository repository;
    private final BrandRepository brandRepository;
    private final ProductCategoryRepository productCategoryRepository;
    private final MongoTemplate mongoTemplate;
    private final InventoryClient inventoryClient;
    private final ReviewClient reviewClient;
    private final ProductSearchIndexer searchIndexer;

    private static final int MAX_COMPARE_PRODUCTS = 3;

    @Override
    public ProductCreateResponse create(ProductRequest request) {
        validateReferences(request);
        Product entity = repository.save(ProductMapper.toEntity(request));
        if (ProductMapper.ensureSkus(entity)) {
            entity = repository.save(entity);
        }
        searchIndexer.upsert(entity);
        return ProductMapper.toCreateResponse(entity);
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
        boolean hasSortBy = StringUtils.hasText(req.getSortBy());
        boolean hasSortDirection = StringUtils.hasText(req.getSortDirection());

        Pageable pageable;
        if (!hasSortBy && !hasSortDirection) {
            // No explicit sort requested: keep Mongo default natural order.
            pageable = PageRequest.of(req.getPage(), req.getSize());
        } else {
            String sortBy = hasSortBy ? req.getSortBy() : "id";
            Sort.Direction direction = "asc".equalsIgnoreCase(req.getSortDirection())
                    ? Sort.Direction.ASC
                    : Sort.Direction.DESC;
            pageable = PageRequest.of(req.getPage(), req.getSize(), Sort.by(direction, sortBy));
        }

        Query query = new Query();

        if (StringUtils.hasText(req.getKeyword())) {
            query.addCriteria(Criteria.where("name")
                    .regex(".*" + TextUtils.toAccentInsensitiveRegex(req.getKeyword()) + ".*", "i"));
        }

        if (StringUtils.hasText(req.getCategoryId())) {
            // Match root category OR any sub-category/collection (e.g. Laptop > Gaming)
            query.addCriteria(new Criteria().orOperator(
                    Criteria.where("categoryId").is(req.getCategoryId()),
                    Criteria.where("subCategoryIds").is(req.getCategoryId())
            ));
        }

        if (StringUtils.hasText(req.getBrandId())) {
            query.addCriteria(Criteria.where("brandId").is(req.getBrandId()));
        }

        if (Boolean.TRUE.equals(req.getAvailable())
                || req.getMinPrice() != null
                || req.getMaxPrice() != null) {

            Criteria priceCriteria = Criteria.where("price");

            if (Boolean.TRUE.equals(req.getAvailable())) {
                priceCriteria = priceCriteria.ne(0);
            }

            if (req.getMinPrice() != null) {
                priceCriteria = priceCriteria.gte(req.getMinPrice());
            }

            if (req.getMaxPrice() != null) {
                priceCriteria = priceCriteria.lte(req.getMaxPrice());
            }

            query.addCriteria(priceCriteria);
        }

        // Build criteria for attribute searches with OR logic
        List<Criteria> attributeCriteria = new ArrayList<>();
        addAttributeCriteria(attributeCriteria, "Dung lượng RAM", req.getRam());
        addAttributeCriteria(attributeCriteria, "Chipset", req.getChipset());
        addAttributeCriteria(attributeCriteria, "Hệ điều hành", req.getOperatingSystem());
        addAttributeCriteria(attributeCriteria, "Bộ nhớ trong", req.getStorage());
        addAttributeCriteria(attributeCriteria, "Tính năng đặc biệt", req.getSpecialFeatures());
        addAttributeCriteria(attributeCriteria, "Tính năng camera", req.getCameraFeatures());
        addAttributeCriteria(attributeCriteria, "Tần số quét", req.getRefreshRate());
        addAttributeCriteria(attributeCriteria, "Kiểu màn hình", req.getScreenType());
        addAttributeCriteria(attributeCriteria, "Công nghệ NFC", req.getNfc());

        if (!attributeCriteria.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(attributeCriteria.toArray(Criteria[]::new)));
        }

        long total = mongoTemplate.count(query, Product.class);

        query.with(pageable);

        List<ProductSummaryResponse> result = mongoTemplate.find(query, Product.class)
                .stream()
                .distinct()
                .map(ProductMapper::toSummaryResponse)
                .collect(Collectors.toCollection(HashSet::new))
                .stream()
                .toList();

        return new PageImpl<>(result, pageable, total);
    }

    private void addAttributeCriteria(List<Criteria> andCriteria, String attributeName, String attributeValues) {
        if (!StringUtils.hasText(attributeValues)) return;

        String[] values = attributeValues.split(",");
        List<Criteria> orCriteria = new ArrayList<>();

        for (String value : values) {
            String trimmed = value.trim();
            if (StringUtils.hasText(trimmed)) {
                orCriteria.add(
                        Criteria.where("attributes")
                                .elemMatch(
                                        Criteria.where("name").is(attributeName)
                                                .and("value").regex(".*" + Pattern.quote(trimmed) + ".*", "i")
                                )
                );
            }
        }

        if (!orCriteria.isEmpty()) {
            andCriteria.add(new Criteria().orOperator(orCriteria.toArray(new Criteria[0])));
        }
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
                .orElseThrow(() -> new NotFoundException("Product", id));
        return toResponse(entity);
    }

    @Override
    public ProductResponse update(String id, ProductRequest request) {
        Product entity = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Product", id));

        validateReferences(request);
        ProductMapper.updateEntity(entity, request);
        ProductMapper.ensureSkus(entity);

        Product saved = repository.save(entity);
        searchIndexer.upsert(saved);
        return toResponse(saved);
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
        searchIndexer.delete(id);
    }

    @Override
    public ProductDetailResponse getDetailById(String id) {
        Product entity = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Product", id));

        Brand brand = brandRepository.findById(entity.getBrandId())
                .orElseThrow(() -> new BrandNotFoundException(entity.getBrandId()));

        ProductCategory category = productCategoryRepository.findById(entity.getCategoryId())
                .orElseThrow(() -> new ProductCategoryNotFoundException(entity.getCategoryId()));

        BigDecimal salePrice = resolveSalePrice(entity.getPrice());
        BigDecimal listPrice = entity.getListPrice() != null ? entity.getListPrice() : salePrice;

        Map<String, Integer> stockBySku = fetchStockBySku(entity);
        Integer totalStock = stockBySku == null ? null
                : stockBySku.values().stream().mapToInt(q -> q != null ? q : 0).sum();
        RatingSummary rating = fetchRating(entity.getId());

        return ProductDetailResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .description(entity.getDescription())
                .videoURL(entity.getVideoURL())
                .listPrice(listPrice)
                .salePrice(salePrice)
                .discountPercent(resolveDiscountPercent(listPrice, salePrice))
                .brandId(brand.getId())
                .brandName(brand.getName())
                .categoryId(category.getId())
                .categoryName(category.getName())
                .subCategoryIds(entity.getSubCategoryIds() != null ? entity.getSubCategoryIds() : List.of())
                .groupKey(entity.getGroupKey())
                .configName(entity.getConfigName())
                .configs(toConfigOptions(entity))
                .stockQuantity(totalStock)
                .averageRating(rating != null ? rating.getAverageRating() : null)
                .totalReviews(rating != null && rating.getTotalReviews() != null ? rating.getTotalReviews() : 0)
                .warrantyMonths(WarrantyParser.monthsOrDefault(entity.getAttributes()))
                .attributes(toDetailAttributeList(entity.getAttributes()))
                .variants(toDetailVariantList(entity, stockBySku))
                .images(entity.getImages())
                .status(entity.getStatus() != null
                        ? ProductDetailResponse.ProductStatus.valueOf(entity.getStatus().name())
                        : ProductDetailResponse.ProductStatus.ACTIVE)
                .build();
    }

    @Override
    public List<ProductSummaryResponse> getByIds(List<String> ids) {
        return repository.findAllById(ids)
                .stream()
                .map(ProductMapper::toSummaryResponse)
                .toList();
    }

    @Override
    public ProductSnapshotResponse getSnapshot(String productId) {
        Product entity = repository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product", productId));
        Product.ProductSku sku = entity.getSkus() != null && !entity.getSkus().isEmpty()
                ? entity.getSkus().get(0) : null;
        return toSnapshot(entity, sku);
    }

    @Override
    public ProductSnapshotResponse getSkuSnapshot(String skuCode) {
        Product entity = repository.findFirstBySkusSku(skuCode)
                .orElseThrow(() -> new NotFoundException("SKU", skuCode));
        Product.ProductSku sku = entity.getSkus().stream()
                .filter(s -> skuCode.equals(s.getSku()))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("SKU", skuCode));
        return toSnapshot(entity, sku);
    }

    @Override
    public List<ProductResponse> getConfigs(String productId) {
        Product entity = repository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product", productId));
        return groupOf(entity).stream().map(this::toResponse).toList();
    }

    @Override
    public List<ProductResponse> getConfigsByName(String name) {
        return repository.findFirstByName(name)
                .map(p -> groupOf(p).stream().map(this::toResponse).toList())
                .orElse(List.of());
    }

    private List<Product> groupOf(Product entity) {
        if (!StringUtils.hasText(entity.getGroupKey())) {
            return List.of(entity);
        }
        return repository.findByGroupKey(entity.getGroupKey()).stream()
                .sorted(java.util.Comparator.comparing(
                        (Product p) -> p.getPrice() != null ? p.getPrice() : BigDecimal.ZERO))
                .toList();
    }

    private ProductSnapshotResponse toSnapshot(Product entity, Product.ProductSku sku) {
        Brand brand = brandRepository.findById(entity.getBrandId())
                .orElseThrow(() -> new BrandNotFoundException(entity.getBrandId()));
        BigDecimal salePrice = sku != null && sku.getPrice() != null ? sku.getPrice() : entity.getPrice();
        BigDecimal listPrice = sku != null && sku.getListPrice() != null ? sku.getListPrice()
                : (entity.getListPrice() != null ? entity.getListPrice() : salePrice);
        String thumbnail = sku != null && StringUtils.hasText(sku.getImage()) ? sku.getImage()
                : (entity.getImages() != null && !entity.getImages().isEmpty() ? entity.getImages().get(0) : null);

        return ProductSnapshotResponse.builder()
                .productId(entity.getId())
                .sku(sku != null ? sku.getSku() : ProductMapper.buildSku(entity.getId(), null))
                .name(entity.getName())
                .configName(entity.getConfigName())
                .color(sku != null ? sku.getColor() : null)
                .brandName(brand.getName())
                .thumbnail(thumbnail)
                .listPrice(listPrice)
                .salePrice(salePrice)
                .vat(BigDecimal.valueOf(10)) // 10% VAT
                .warrantyMonths(WarrantyParser.monthsOrDefault(entity.getAttributes()))
                .build();
    }

    @Override
    public void updateStatus(String id, String status) {
        Product entity = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Product", id));
        entity.setStatus(Product.ProductStatus.valueOf(status.toUpperCase()));
        repository.save(entity);
    }

    @Override
    public SearchSuggestResponse suggest(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return SearchSuggestResponse.builder().suggestions(List.of()).build();
        }

        Query query = new Query();
        query.addCriteria(Criteria.where("name")
                .regex(".*" + TextUtils.toAccentInsensitiveRegex(keyword) + ".*", "i"));
        query.limit(10);

        List<SearchSuggestResponse.SuggestItem> items = mongoTemplate.find(query, Product.class)
                .stream()
                .map(p -> {
                    Product.ProductSku cheapest = cheapestSku(p);
                    return SearchSuggestResponse.SuggestItem.builder()
                            .type("PRODUCT")
                            .id(p.getId())
                            .text(p.getName())
                            .thumbnail(p.getImages() != null && !p.getImages().isEmpty() ? p.getImages().get(0) : null)
                            .price(p.getPrice())
                            .listPrice(p.getListPrice() != null ? p.getListPrice() : p.getPrice())
                            .sku(cheapest != null ? cheapest.getSku() : null)
                            .build();
                })
                .toList();

        return SearchSuggestResponse.builder().suggestions(items).build();
    }

    private Product.ProductSku cheapestSku(Product product) {
        if (product.getSkus() == null) {
            return null;
        }
        return product.getSkus().stream()
                .filter(s -> s != null && s.getSku() != null)
                .min(java.util.Comparator.comparing(
                        (Product.ProductSku s) -> s.getPrice() != null ? s.getPrice() : BigDecimal.valueOf(Long.MAX_VALUE)))
                .orElse(null);
    }

    @Override
    public ProductCompareResponse compare(List<String> productIds) {
        List<String> ids = productIds == null ? List.of() : productIds.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .toList();
        if (ids.size() < 2 || ids.size() > MAX_COMPARE_PRODUCTS) {
            throw new ValidationException("Provide between 2 and " + MAX_COMPARE_PRODUCTS
                    + " distinct product ids to compare");
        }

        Map<String, Product> byId = new HashMap<>();
        repository.findAllById(ids).forEach(p -> byId.put(p.getId(), p));
        List<Product> products = new ArrayList<>();
        for (String id : ids) {
            Product product = byId.get(id);
            if (product == null) {
                throw new NotFoundException("Product", id);
            }
            products.add(product);
        }

        long distinctCategories = products.stream().map(Product::getCategoryId).distinct().count();
        if (distinctCategories > 1) {
            throw new ValidationException("Products must belong to the same category to be compared");
        }

        List<ProductCompareResponse.ProductCompareItem> items = products.stream()
                .map(p -> {
                    String brandName = brandRepository.findById(p.getBrandId())
                            .map(Brand::getName).orElse("Unknown");
                    String categoryName = productCategoryRepository.findById(p.getCategoryId())
                            .map(ProductCategory::getName).orElse("Unknown");
                    Map<String, Integer> stockBySku = fetchStockBySku(p);

                    return ProductCompareResponse.ProductCompareItem.builder()
                            .id(p.getId())
                            .name(p.getName())
                            .brandName(brandName)
                            .categoryId(p.getCategoryId())
                            .categoryName(categoryName)
                            .price(p.getPrice())
                            .listPrice(p.getListPrice() != null ? p.getListPrice() : p.getPrice())
                            .thumbnail(p.getImages() != null && !p.getImages().isEmpty() ? p.getImages().get(0) : null)
                            .averageRating(resolveAverageRating(p.getId()))
                            .skus(p.getSkus() == null ? List.of() : p.getSkus().stream()
                                    .map(s -> ProductCompareResponse.SkuItem.builder()
                                            .sku(s.getSku())
                                            .color(s.getColor())
                                            .price(s.getPrice())
                                            .stockQuantity(stockBySku == null ? null
                                                    : stockBySku.getOrDefault(s.getSku(), 0))
                                            .build())
                                    .toList())
                            .attributes(p.getAttributes() != null ? p.getAttributes().stream()
                                    .map(a -> ProductCompareResponse.AttributeItem.builder()
                                            .group(a.getGroup())
                                            .name(a.getName())
                                            .value(a.getValue())
                                            .build())
                                    .toList() : List.of())
                            .build();
                })
                .toList();

        return ProductCompareResponse.builder().products(items).build();
    }

    @Override
    public ReindexSearchResponse reindexSearch() {
        return searchIndexer.reindexAll();
    }


    private List<ProductDetailResponse.ProductAttributeResponse> toDetailAttributeList(List<Product.ProductAttribute> attributes) {
        if (attributes == null) return List.of();
        return attributes.stream()
                .map(a -> ProductDetailResponse.ProductAttributeResponse.builder()
                        .group(a.getGroup())
                        .name(a.getName())
                        .value(a.getValue())
                        .build())
                .toList();
    }

    private List<ProductDetailResponse.ProductVariantResponse> toDetailVariantList(Product product, Map<String, Integer> stockBySku) {
        if (product.getSkus() == null) return List.of();
        BigDecimal basePrice = product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;
        return product.getSkus().stream()
                .map(v -> ProductDetailResponse.ProductVariantResponse.builder()
                        .sku(v.getSku())
                        .color(v.getColor())
                        .price(v.getPrice())
                        .listPrice(v.getListPrice())
                        .image(v.getImage())
                        .additionalPrice(v.getPrice() != null ? v.getPrice().subtract(basePrice) : BigDecimal.ZERO)
                        .stockQuantity(stockBySku == null ? null : stockBySku.getOrDefault(v.getSku(), 0))
                        .build())
                .toList();
    }

    private List<ProductDetailResponse.ConfigOption> toConfigOptions(Product product) {
        return groupOf(product).stream()
                .map(p -> ProductDetailResponse.ConfigOption.builder()
                        .productId(p.getId())
                        .configName(StringUtils.hasText(p.getConfigName()) ? p.getConfigName() : p.getName())
                        .price(p.getPrice())
                        .selected(p.getId().equals(product.getId()))
                        .build())
                .toList();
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

    private BigDecimal resolveSalePrice(BigDecimal listPrice) {
        return listPrice != null ? listPrice : BigDecimal.ZERO;
    }

    private BigDecimal resolveDiscountPercent(BigDecimal listPrice, BigDecimal salePrice) {
        if (listPrice == null || listPrice.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return listPrice.subtract(salePrice).multiply(BigDecimal.valueOf(100)).divide(listPrice, 2, RoundingMode.HALF_UP);
    }

    private Map<String, Integer> fetchStockBySku(Product product) {
        if (product.getSkus() == null || product.getSkus().isEmpty()) {
            return Map.of();
        }
        List<String> skus = product.getSkus().stream().map(Product.ProductSku::getSku).toList();
        StockBatchResponse response = inventoryClient.getStockBatch(new StockBatchRequest(skus));
        if (response == null) {
            return null;
        }
        Map<String, Integer> stock = new HashMap<>();
        if (response.getItems() != null) {
            response.getItems().forEach(i -> stock.put(i.getSku(), i.getAvailableQuantity()));
        }
        return stock;
    }

    private RatingSummary fetchRating(String productId) {
        return reviewClient.getRatingSummary(productId);
    }

    private Double resolveAverageRating(String productId) {
        RatingSummary summary = fetchRating(productId);
        return summary != null ? summary.getAverageRating() : null;
    }
}
