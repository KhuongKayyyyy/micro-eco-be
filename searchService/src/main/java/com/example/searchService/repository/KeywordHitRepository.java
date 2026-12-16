package com.example.searchService.repository;

import com.example.searchService.entity.KeywordHit;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface KeywordHitRepository extends MongoRepository<KeywordHit, String> {

    List<KeywordHit> findTop10ByOrderByHitsDesc();
}
