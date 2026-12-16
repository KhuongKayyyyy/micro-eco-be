package com.example.productService.service.impl;

import com.example.productService.dto.article.ArticleRequest;
import com.example.productService.dto.article.ArticleResponse;
import com.example.productService.entity.Article;
import com.example.productService.exceptions.ProductCategoryNotFoundException;
import com.example.productService.mapper.ArticleMapper;
import com.example.productService.repository.ArticleRepository;
import com.example.productService.repository.ProductCategoryRepository;
import com.example.productService.service.ArticleService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ArticleServiceImpl implements ArticleService {
    private final ArticleRepository repository;
    private final ProductCategoryRepository productCategoryRepository;
    private final MongoTemplate mongoTemplate;

    @Override
    public ArticleResponse create(ArticleRequest request) {
        validateCategory(request.getCategoryId());
        Article entity = ArticleMapper.toEntity(request);
        Article saved = repository.save(entity);
        return ArticleMapper.toResponse(saved, null);
    }

    @Override
    public List<ArticleResponse> getAll() {
        return repository.findAll()
                .stream()
                .map(entity -> ArticleMapper.toResponse(entity, null))
                .toList();
    }

    @Override
    public List<ArticleResponse> getByCategoryId(String categoryId) {
        Query query = new Query(Criteria.where("categoryId").is(categoryId));

        return mongoTemplate.find(query, Article.class)
                .stream()
                .map(entity -> ArticleMapper.toResponse(entity, null))
                .toList();
    }

    @Override
    public ArticleResponse getById(String id) {
        Article entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Article not found"));
        return ArticleMapper.toResponse(entity, null);
    }

    @Override
    public ArticleResponse update(String id, ArticleRequest request) {
        Article entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Article not found"));

        validateCategory(request.getCategoryId());
        ArticleMapper.updateEntity(entity, request);
        Article saved = repository.save(entity);
        return ArticleMapper.toResponse(saved, null);
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }

    private void validateCategory(String categoryId) {
        if (!productCategoryRepository.existsById(categoryId)) {
            throw new ProductCategoryNotFoundException(categoryId);
        }
    }
}

