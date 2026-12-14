package com.cesvasza.chat.claude.springboot.inventarioapp.app.mappers;

import com.cesvasza.chat.claude.springboot.inventarioapp.app.dtos.ProductDto;
import com.cesvasza.chat.claude.springboot.inventarioapp.app.models.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    /** entity -> dto */
    public ProductDto toDto(Product entity) {
        return new ProductDto(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getPrice());
    }

    /** dto -> new entity (id and audit fields are managed by JPA) */
    public Product toEntity(ProductDto dto) {
        return new Product(dto.name(), dto.description(), dto.price());
    }

    /** copy editable fields of the dto onto an existing (managed) entity */
    public void updateEntity(ProductDto dto, Product entity) {
        entity.setName(dto.name());
        entity.setDescription(dto.description());
        entity.setPrice(dto.price());
    }
}
