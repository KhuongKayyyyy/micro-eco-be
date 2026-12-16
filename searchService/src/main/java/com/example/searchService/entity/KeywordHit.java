package com.example.searchService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "keyword_hits")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KeywordHit {

    @Id
    private String keyword;

    private Integer hits;
}
