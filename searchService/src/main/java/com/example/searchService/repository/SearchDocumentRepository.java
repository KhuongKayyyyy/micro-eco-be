package com.example.searchService.repository;

import com.example.searchService.entity.SearchDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface SearchDocumentRepository extends MongoRepository<SearchDocument, String> {

    List<SearchDocument> findByBrandId(String brandId);

    List<SearchDocument> findByCategoryId(String categoryId);
}
