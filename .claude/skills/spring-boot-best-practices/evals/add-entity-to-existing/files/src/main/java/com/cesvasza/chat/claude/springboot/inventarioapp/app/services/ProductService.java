package com.cesvasza.chat.claude.springboot.inventarioapp.app.services;

import com.cesvasza.chat.claude.springboot.inventarioapp.app.dtos.ProductDto;
import com.cesvasza.chat.claude.springboot.inventarioapp.app.exceptions.ResourceNotFoundException;
import com.cesvasza.chat.claude.springboot.inventarioapp.app.mappers.ProductMapper;
import com.cesvasza.chat.claude.springboot.inventarioapp.app.models.Product;
import com.cesvasza.chat.claude.springboot.inventarioapp.app.repositories.ProductRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;

    public ProductService(ProductRepository productRepository, ProductMapper productMapper) {
        this.productRepository = productRepository;
        this.productMapper = productMapper;
    }

    public List<ProductDto> findAll() {
        return productRepository.findAll().stream().map(productMapper::toDto).toList();
    }

    public ProductDto findById(Long id) {
        return productMapper.toDto(getOrThrow(id));
    }

    @Transactional
    public ProductDto create(ProductDto dto) {
        Product saved = productRepository.save(productMapper.toEntity(dto));
        return productMapper.toDto(saved);
    }

    @Transactional
    public ProductDto update(Long id, ProductDto dto) {
        Product entity = getOrThrow(id);
        productMapper.updateEntity(dto, entity);
        return productMapper.toDto(entity); // managed entity: flushed on commit
    }

    @Transactional
    public void delete(Long id) {
        productRepository.delete(getOrThrow(id));
    }

    private Product getOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }
}
