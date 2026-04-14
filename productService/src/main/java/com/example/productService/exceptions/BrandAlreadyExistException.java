package com.example.productService.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class BrandAlreadyExistException extends RuntimeException {
    public BrandAlreadyExistException(String message) {
        super("Brand already exists: " + message);
    }
}
