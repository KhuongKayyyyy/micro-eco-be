package com.example.searchService.service;

import com.example.searchService.entity.KeywordHit;
import com.example.searchService.entity.SearchDocument;
import com.example.searchService.repository.KeywordHitRepository;
import com.example.searchService.repository.SearchDocumentRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);

    private final SearchDocumentRepository searchDocumentRepository;
    private final KeywordHitRepository keywordHitRepository;

    public SearchResponse search(@Valid SearchQuery request) {
        String keyword = request.getKeyword();
        if (keyword != null && !keyword.isBlank()) {
            incrementKeywordHit(normalize(keyword));
        }
        List<SearchDocument> matched = searchDocumentRepository.findAll().stream()
                .filter(doc -> matchesKeyword(doc, keyword))
                .filter(doc -> request.getBrandId() == null || request.getBrandId().equals(doc.getBrandId()))
                .filter(doc -> request.getCategoryId() == null || request.getCategoryId().equals(doc.getCategoryId()))
                .filter(doc -> request.getMinPrice() == null
                        || (doc.getPrice() != null && doc.getPrice().compareTo(request.getMinPrice()) >= 0))
                .filter(doc -> request.getMaxPrice() == null
                        || (doc.getPrice() != null && doc.getPrice().compareTo(request.getMaxPrice()) <= 0))
                .toList();

        List<SearchItem> items = matched.stream()
                .sorted(sorter(request.getSortBy(), request.getSortDirection()))
                .skip((long) request.getPage() * request.getSize())
                .limit(request.getSize())
                .map(SearchItem::from)
                .toList();

        return SearchResponse.builder()
                .items(items)
                .page(request.getPage())
                .size(request.getSize())
                .total(matched.size())
                .build();
    }

    public SuggestResponse suggest(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return SuggestResponse.builder().suggestions(List.of()).build();
        }
        List<String> suggestions = searchDocumentRepository.findAll().stream()
                .filter(doc -> matchesKeyword(doc, keyword))
                .sorted(Comparator.comparing(SearchDocument::getUpdatedAt,
                        Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder())).reversed())
                .limit(10)
                .map(SearchDocument::getName)
                .toList();
        return SuggestResponse.builder().suggestions(suggestions).build();
    }

    public TrendingKeywordsResponse trendingKeywords() {
        List<TrendingKeywordItem> items = keywordHitRepository.findTop10ByOrderByHitsDesc().stream()
                .map(hit -> TrendingKeywordItem.builder()
                        .keyword(hit.getKeyword())
                        .hits(hit.getHits())
                        .build())
                .toList();
        return TrendingKeywordsResponse.builder().items(items).build();
    }

    public FilterMetadataResponse filterMetadata() {
        List<SearchDocument> documents = searchDocumentRepository.findAll();
        List<String> brands = documents.stream()
                .map(SearchDocument::getBrandName)
                .filter(value -> value != null && !value.isBlank())
                .distinct()
                .sorted()
                .toList();
        List<String> categories = documents.stream()
                .map(SearchDocument::getCategoryName)
                .filter(value -> value != null && !value.isBlank())
                .distinct()
                .sorted()
                .toList();
        BigDecimal minPrice = documents.stream().map(SearchDocument::getPrice).filter(java.util.Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        BigDecimal maxPrice = documents.stream().map(SearchDocument::getPrice).filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        return FilterMetadataResponse.builder()
                .brands(brands)
                .categories(categories)
                .minPrice(minPrice)
                .maxPrice(maxPrice)
                .build();
    }

    public IndexResponse indexProduct(@Valid IndexProductRequest request) {
        SearchDocument document = toDocument(request);
        log.info("Indexing product {}", document.getProductId());
        searchDocumentRepository.save(document);
        return IndexResponse.builder().indexed(1).build();
    }

    /** Upserts many products at once (used by the product-side full reindex). */
    public IndexResponse indexProductsBatch(@Valid IndexProductsBatchRequest request) {
        List<SearchDocument> documents = request.getProducts().stream().map(this::toDocument).toList();
        searchDocumentRepository.saveAll(documents);
        log.info("Indexed {} products in one batch", documents.size());
        return IndexResponse.builder().indexed(documents.size()).build();
    }

    private SearchDocument toDocument(IndexProductRequest request) {
        return SearchDocument.builder()
                .productId(request.getProductId())
                .name(request.getName())
                .brandId(request.getBrandId())
                .brandName(request.getBrandName())
                .categoryId(request.getCategoryId())
                .categoryName(request.getCategoryName())
                .description(request.getDescription())
                .price(request.getPrice())
                .thumbnail(request.getThumbnail())
                .keywords(request.getKeywords() != null ? new ArrayList<>(request.getKeywords()) : new ArrayList<>())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public void deleteProductIndex(String productId) {
        log.info("Deleting product index {}", productId);
        searchDocumentRepository.deleteById(productId);
    }

    /**
     * SearchService owns no product data, so the rebuild is driven by productService
     * ({@code POST /internal/v1/products/reindex-search}), which pushes batches to the batch index endpoint.
     * This method only reports how many documents are currently indexed.
     */
    public IndexResponse reindexFull() {
        return IndexResponse.builder().indexed((int) searchDocumentRepository.count()).build();
    }

    private void incrementKeywordHit(String keyword) {
        KeywordHit hit = keywordHitRepository.findById(keyword)
                .orElse(KeywordHit.builder().keyword(keyword).hits(0).build());
        hit.setHits(hit.getHits() + 1);
        keywordHitRepository.save(hit);
    }

    private boolean matchesKeyword(SearchDocument doc, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String q = normalize(keyword);
        return contains(doc.getName(), q)
                || contains(doc.getDescription(), q)
                || contains(doc.getBrandName(), q)
                || contains(doc.getCategoryName(), q)
                || (doc.getKeywords() != null && doc.getKeywords().stream().anyMatch(item -> contains(item, q)));
    }

    private boolean contains(String text, String normalizedKeyword) {
        return text != null && normalize(text).contains(normalizedKeyword);
    }

    /** Lower-cases, trims and removes diacritics so that matching is case- and accent-insensitive. */
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = java.text.Normalizer.normalize(text.trim(), java.text.Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "")
                .replace('\u0111', 'd')
                .replace('\u0110', 'd')
                .toLowerCase();
    }

    private java.util.Comparator<SearchDocument> sorter(String sortBy, String sortDirection) {
        java.util.Comparator<SearchDocument> comparator;
        if ("price".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparing(SearchDocument::getPrice, Comparator.nullsLast(Comparator.<BigDecimal>naturalOrder()));
        } else if ("name".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparing(SearchDocument::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
        } else {
            comparator = Comparator.comparing(SearchDocument::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
        }
        if ("asc".equalsIgnoreCase(sortDirection)) {
            return comparator;
        }
        return comparator.reversed();
    }

    @Data
    public static class SearchQuery {
        private String keyword;
        private String brandId;
        private String categoryId;
        private BigDecimal minPrice;
        private BigDecimal maxPrice;
        private String sortBy;
        private String sortDirection;
        @Min(0)
        private int page = 0;
        @Min(1)
        private int size = 20;
    }

    @Data
    @Builder
    public static class SearchResponse {
        private List<SearchItem> items;
        private long total;
        private int page;
        private int size;
    }

    @Data
    @Builder
    public static class SearchItem {
        private String productId;
        private String name;
        private String brandName;
        private String categoryName;
        private String thumbnail;
        private BigDecimal price;

        private static SearchItem from(SearchDocument document) {
            return SearchItem.builder()
                    .productId(document.getProductId())
                    .name(document.getName())
                    .brandName(document.getBrandName())
                    .categoryName(document.getCategoryName())
                    .thumbnail(document.getThumbnail())
                    .price(document.getPrice())
                    .build();
        }
    }

    @Data
    @Builder
    public static class SuggestResponse {
        private List<String> suggestions;
    }

    @Data
    @Builder
    public static class TrendingKeywordsResponse {
        private List<TrendingKeywordItem> items;
    }

    @Data
    @Builder
    public static class TrendingKeywordItem {
        private String keyword;
        private Integer hits;
    }

    @Data
    @Builder
    public static class FilterMetadataResponse {
        private List<String> brands;
        private List<String> categories;
        private BigDecimal minPrice;
        private BigDecimal maxPrice;
    }

    @Data
    public static class IndexProductRequest {
        @NotBlank
        private String productId;
        @NotBlank
        private String name;
        private String brandId;
        private String brandName;
        private String categoryId;
        private String categoryName;
        private String description;
        @NotNull
        private BigDecimal price;
        private String thumbnail;
        private List<String> keywords;
    }

    @Data
    public static class IndexProductsBatchRequest {
        @NotNull
        @Valid
        private List<IndexProductRequest> products;
    }

    @Data
    @Builder
    public static class IndexResponse {
        private Integer indexed;
    }
}
