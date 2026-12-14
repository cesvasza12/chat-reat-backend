package com.cesvasza.chat.claude.springboot.inventarioapp.app.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Request and response body for products.
 * {@code id} is ignored on create/update input and filled on output.
 * Audit fields (createdAt/updatedAt) are intentionally not exposed.
 */
public record ProductDto(
        Long id,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        @NotNull @PositiveOrZero BigDecimal price) {
}
