package com.example.productService.repository;

import com.example.productService.entity.Article;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ArticleRepository extends MongoRepository<Article, String> {
	List<Article> findByCategoryId(String categoryId);
}

