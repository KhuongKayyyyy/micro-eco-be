package com.example.productService.service.impl;

import com.example.productService.dto.brand.BrandRequest;
import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.entity.Brand;
import com.example.productService.exceptions.BrandAlreadyExistException;
import com.example.productService.mapper.BrandMapper;
import com.example.productService.repository.BrandRepository;
import com.example.productService.service.BrandService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BrandServiceImpl implements BrandService {
    private final BrandRepository repository;


    @Override
    public BrandResponse create(BrandRequest request) {
        if (repository.existsByName(request.getName())) {
            throw new BrandAlreadyExistException(request.getName());
        }
        Brand entity = BrandMapper.toEntity(request);
        return BrandMapper.toResponse(repository.save(entity));
    }

    @Override
    public List<BrandResponse> findAll() {
        return repository.findAll()
                .stream()
                .map(BrandMapper::toResponse)
                .toList();
    }

    @Override
    public BrandResponse findById(String id) {
        Brand entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Brand not found"));
        return BrandMapper.toResponse(entity);
    }

    @Override
    public BrandResponse update(String id, BrandRequest request) {
        Brand entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Brand not found"));

        BrandMapper.updateEntity(entity, request);

        return BrandMapper.toResponse(repository.save(entity));
    }

    @Override
    public void delete(String id) {

    }
}
