package com.example.productService.service.impl;

import com.example.productService.client.InventoryClient;
import com.example.productService.client.ReviewClient;
import com.example.productService.dto.product.ProductCompareResponse;
import com.example.productService.entity.Product;
import com.example.productService.repository.BrandRepository;
import com.example.productService.repository.ProductCategoryRepository;
import com.example.productService.repository.ProductRepository;
import com.example.shared.exception.NotFoundException;
import com.example.shared.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductServiceImplCompareTest {

    private ProductRepository repository;
    private ProductServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(ProductRepository.class);
        BrandRepository brands = Mockito.mock(BrandRepository.class);
        ProductCategoryRepository categories = Mockito.mock(ProductCategoryRepository.class);
        Mockito.when(brands.findById(Mockito.anyString())).thenReturn(Optional.empty());
        Mockito.when(categories.findById(Mockito.anyString())).thenReturn(Optional.empty());
        service = new ProductServiceImpl(repository, brands, categories, Mockito.mock(MongoTemplate.class),
                Mockito.mock(InventoryClient.class), Mockito.mock(ReviewClient.class),
                Mockito.mock(ProductSearchIndexer.class));
    }

    private Product product(String id, String categoryId) {
        return Product.builder()
                .id(id)
                .name("Product " + id)
                .categoryId(categoryId)
                .brandId("b1")
                .price(BigDecimal.TEN)
                .skus(List.of(Product.ProductSku.builder().sku("SKU-" + id).color("Black").price(BigDecimal.TEN).build()))
                .build();
    }

    @Test
    void rejectsFewerThanTwoOrMoreThanThreeIds() {
        assertThrows(ValidationException.class, () -> service.compare(List.of("a")));
        assertThrows(ValidationException.class, () -> service.compare(List.of("a", "a")));
        assertThrows(ValidationException.class, () -> service.compare(List.of("a", "b", "c", "d")));
    }

    @Test
    void unknownIdIsNotFound() {
        Mockito.when(repository.findAllById(List.of("a", "b"))).thenReturn(List.of(product("a", "c1")));
        assertThrows(NotFoundException.class, () -> service.compare(List.of("a", "b")));
    }

    @Test
    void rejectsDifferentCategories() {
        Mockito.when(repository.findAllById(List.of("a", "b")))
                .thenReturn(List.of(product("a", "c1"), product("b", "c2")));
        assertThrows(ValidationException.class, () -> service.compare(List.of("a", "b")));
    }

    @Test
    void keepsRequestedOrderAndReturnsSkus() {
        Mockito.when(repository.findAllById(List.of("b", "a")))
                .thenReturn(List.of(product("a", "c1"), product("b", "c1")));

        ProductCompareResponse response = service.compare(List.of("b", "a"));

        assertEquals("b", response.getProducts().get(0).getId());
        assertEquals("a", response.getProducts().get(1).getId());
        assertEquals("c1", response.getProducts().get(0).getCategoryId());
        assertEquals("SKU-b", response.getProducts().get(0).getSkus().get(0).getSku());
    }
}
