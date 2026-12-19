package com.example.searchService.service;

import com.example.searchService.entity.SearchDocument;
import com.example.searchService.repository.KeywordHitRepository;
import com.example.searchService.repository.SearchDocumentRepository;
import com.example.searchService.service.SearchService.IndexProductRequest;
import com.example.searchService.service.SearchService.IndexProductsBatchRequest;
import com.example.searchService.service.SearchService.SearchQuery;
import com.example.searchService.service.SearchService.SearchResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SearchServiceTest {

    private SearchDocumentRepository documents;
    private KeywordHitRepository hits;
    private SearchService service;

    @BeforeEach
    void setUp() {
        documents = Mockito.mock(SearchDocumentRepository.class);
        hits = Mockito.mock(KeywordHitRepository.class);
        Mockito.when(hits.findById(Mockito.anyString())).thenReturn(Optional.empty());
        service = new SearchService(documents, hits);
    }

    private SearchDocument doc(String id, String name, String price) {
        return SearchDocument.builder()
                .productId(id)
                .name(name)
                .brandId("b1")
                .categoryId("c1")
                .price(price == null ? null : new BigDecimal(price))
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    void keywordMatchIsCaseAndAccentInsensitive() {
        Mockito.when(documents.findAll()).thenReturn(List.of(
                doc("1", "Laptop Gaming \u0110\u1eb9p", "100"),
                doc("2", "Phone", "50")));
        SearchQuery query = new SearchQuery();
        query.setKeyword("dep");

        SearchResponse response = service.search(query);

        assertEquals(1, response.getTotal());
        assertEquals("1", response.getItems().get(0).getProductId());
    }

    @Test
    void filtersPagingAndNullPricesAreHandled() {
        Mockito.when(documents.findAll()).thenReturn(List.of(
                doc("1", "A phone", "10"),
                doc("2", "B phone", "20"),
                doc("3", "C phone", "30"),
                doc("4", "D phone", null)));
        SearchQuery query = new SearchQuery();
        query.setKeyword("PHONE");
        query.setMinPrice(new BigDecimal("15"));
        query.setSortBy("price");
        query.setSortDirection("asc");
        query.setSize(1);
        query.setPage(1);

        SearchResponse response = service.search(query);

        assertEquals(2, response.getTotal());
        assertEquals(1, response.getItems().size());
        assertEquals("3", response.getItems().get(0).getProductId());
    }

    @Test
    void batchIndexSavesAllDocuments() {
        IndexProductRequest one = new IndexProductRequest();
        one.setProductId("1");
        one.setName("One");
        one.setPrice(BigDecimal.TEN);
        IndexProductRequest two = new IndexProductRequest();
        two.setProductId("2");
        two.setName("Two");
        two.setPrice(BigDecimal.ONE);
        IndexProductsBatchRequest request = new IndexProductsBatchRequest();
        request.setProducts(List.of(one, two));

        assertEquals(2, service.indexProductsBatch(request).getIndexed());
        Mockito.verify(documents).saveAll(Mockito.anyList());
    }
}
