package com.example.productService.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

@Document(collection = "brand")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Brand {
    @Id
    private String id;
    private String name;
    private String image;
    /** Root categories this brand sells in (Apple -> Phone, Laptop, Tablet, Smartwatch...). */
    @Indexed
    private List<String> categoryIds;
}
