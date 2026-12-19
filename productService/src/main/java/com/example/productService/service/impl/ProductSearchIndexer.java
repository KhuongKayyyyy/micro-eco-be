package com.example.productService.service.impl;

import com.example.productService.client.SearchClient;
import com.example.productService.client.dto.SearchIndexBatchRequest;
import com.example.productService.client.dto.SearchIndexProduct;
import com.example.productService.client.dto.SearchIndexResponse;
import com.example.productService.dto.internal.ReindexSearchResponse;
import com.example.productService.entity.Brand;
import com.example.productService.entity.Product;
import com.example.productService.entity.ProductCategory;
import com.example.productService.repository.BrandRepository;
import com.example.productService.repository.ProductCategoryRepository;
import com.example.productService.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pushes products to SearchService. Failures are logged and swallowed: search being down
 * must never fail a product write.
 */
@Component
@RequiredArgsConstructor
public class ProductSearchIndexer {

    private static final Logger log = LoggerFactory.getLogger(ProductSearchIndexer.class);
    private static final int MAX_DESCRIPTION_LENGTH = 500;

    private final SearchClient searchClient;
    private final ProductRepository productRepository;
    private final BrandRepository brandRepository;
    private final ProductCategoryRepository productCategoryRepository;

    @Value("${search.index.batch-size:50}")
    private int batchSize;

    public void upsert(Product product) {
        try {
            String brandName = brandRepository.findById(product.getBrandId()).map(Brand::getName).orElse(null);
            String categoryName = productCategoryRepository.findById(product.getCategoryId())
                    .map(ProductCategory::getName).orElse(null);
            searchClient.indexProduct(toIndexProduct(product, brandName, categoryName));
        } catch (RuntimeException e) {
            log.warn("Could not index product {}: {}", product.getId(), e.getMessage());
        }
    }

    public void delete(String productId) {
        try {
            searchClient.deleteProduct(productId);
        } catch (RuntimeException e) {
            log.warn("Could not remove product {} from the search index: {}", productId, e.getMessage());
        }
    }

    /** Pages through every product and pushes it to SearchService in batches. */
    public ReindexSearchResponse reindexAll() {
        Map<String, String> brandNames = new HashMap<>();
        brandRepository.findAll().forEach(b -> brandNames.put(b.getId(), b.getName()));
        Map<String, String> categoryNames = new HashMap<>();
        productCategoryRepository.findAll().forEach(c -> categoryNames.put(c.getId(), c.getName()));

        int size = Math.max(1, batchSize);
        long total = 0;
        long indexed = 0;
        int page = 0;
        Page<Product> current;
        do {
            current = productRepository.findAll(PageRequest.of(page, size, Sort.by("id")));
            List<SearchIndexProduct> batch = current.getContent().stream()
                    .map(p -> toIndexProduct(p, brandNames.get(p.getBrandId()), categoryNames.get(p.getCategoryId())))
                    .toList();
            total += batch.size();
            if (!batch.isEmpty()) {
                indexed += pushBatch(batch);
            }
            page++;
        } while (current.hasNext());

        log.info("Search reindex finished: total={}, indexed={}", total, indexed);
        return ReindexSearchResponse.builder()
                .total(total)
                .indexed(indexed)
                .failed(total - indexed)
                .build();
    }

    private int pushBatch(List<SearchIndexProduct> batch) {
        try {
            SearchIndexResponse response = searchClient.indexProductsBatch(new SearchIndexBatchRequest(batch));
            return response != null && response.getIndexed() != null ? response.getIndexed() : 0;
        } catch (RuntimeException e) {
            log.warn("Reindex batch of {} products failed: {}", batch.size(), e.getMessage());
            return 0;
        }
    }

    static SearchIndexProduct toIndexProduct(Product product, String brandName, String categoryName) {
        Set<String> keywords = new LinkedHashSet<>();
        if (StringUtils.hasText(product.getConfigName())) {
            keywords.add(product.getConfigName());
        }
        if (product.getSkus() != null) {
            product.getSkus().stream()
                    .map(Product.ProductSku::getColor)
                    .filter(StringUtils::hasText)
                    .forEach(keywords::add);
        }
        String description = product.getDescription();
        if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            description = description.substring(0, MAX_DESCRIPTION_LENGTH);
        }
        return SearchIndexProduct.builder()
                .productId(product.getId())
                .name(product.getName())
                .brandId(product.getBrandId())
                .brandName(brandName)
                .categoryId(product.getCategoryId())
                .categoryName(categoryName)
                .description(description)
                .price(product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO)
                .thumbnail(product.getImages() != null && !product.getImages().isEmpty()
                        ? product.getImages().get(0) : null)
                .keywords(new ArrayList<>(keywords))
                .build();
    }
}
