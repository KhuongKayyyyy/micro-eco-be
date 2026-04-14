package com.example.productService.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ProductCategoryNotFoundException extends RuntimeException {
    public ProductCategoryNotFoundException(String categoryId) {
        super("Category not found with id: " + categoryId);
    }
}

