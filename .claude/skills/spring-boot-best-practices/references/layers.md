# Layers: reference implementation

Verified example (Spring Boot 4.2.0, Java 21) for a `Product` resource. `{basePackage}` is
`com.cesvasza.chat.claude.springboot.<segment>.app`. Copy the shape, rename the resource,
and adapt the fields. Every class uses constructor injection (no `@Autowired` on fields)
because it keeps dependencies explicit, final and easy to test.

## Contents
1. Entity (`models`)
2. DTO record (`dtos`)
3. Mapper (`mappers`)
4. Repository (`repositories`)
5. Service (`services`)
6. REST controller (`controllers` or `controllers/api`)
7. Errors (`exceptions`)
8. Checklist for a new or modified resource

## 1. Entity — `models/Product.java`
- `@Entity` + `@Table` with a plural snake_case table name.
- Audit columns live **only** here (`created_at`, `updated_at` via `@CreationTimestamp` / `@UpdateTimestamp`).
- Protected no-arg constructor for JPA, public constructor for the mapper, setters only for editable fields.
- Sensitive fields (e.g. `password`) also live only here; store them hashed, never in plain text.

```java
package {basePackage}.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Product() {
        // required by JPA
    }

    public Product(String name, String description, BigDecimal price) {
        this.name = name;
        this.description = description;
        this.price = price;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
```

## 2. DTO — `dtos/ProductDto.java`
- A `record`, used as both request and response body (one DTO per resource).
- Bean Validation annotations sit on the record components; the controller activates them with `@Valid`.
- **Excluded on purpose**: `password` (or any secret/hash/token), `createdAt`, `updatedAt`, `created_at`,
  `updated_at`, `create_at`, `update_at`. They are server-managed or sensitive, so they never travel in JSON.
- `id` is present for responses; on input the service ignores it (create) or takes it from the path (update).
- If a resource must *receive* a secret (e.g. a user registering a password), do not add it to the shared DTO;
  add a dedicated input record such as `UserCreateRequest(…, String password)` only for that endpoint and say
  why. The shared DTO stays free of secrets.

```java
package {basePackage}.dtos;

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
```

## 3. Mapper — `mappers/ProductMapper.java`
- A plain `@Component`; the conversion is explicit, so it is obvious which fields cross the boundary.
- `toDto(entity)` (entity -> dto), `toEntity(dto)` (dto -> entity), and `updateEntity(dto, entity)` for PUT.
- The mapper never touches ids or audit fields of the entity, and never calls repositories.

```java
package {basePackage}.mappers;

import {basePackage}.dtos.ProductDto;
import {basePackage}.models.Product;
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
```

## 4. Repository — `repositories/ProductRepository.java`
- An interface extending `JpaRepository<Entity, IdType>`. No implementation class.
- Add derived queries (`findByNameContainingIgnoreCase`) or `@Query` only when a service needs them.

```java
package {basePackage}.repositories;

import {basePackage}.models.Product;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByNameContainingIgnoreCase(String name);
}
```

## 5. Service — `services/ProductService.java`
- Owns business rules and transactions: class-level `@Transactional(readOnly = true)`, `@Transactional` on writes.
- Talks to repositories, converts with the mapper, and only ever returns DTOs.
- Throws domain exceptions (`ResourceNotFoundException`) instead of returning `null` or `Optional` to controllers.
- A concrete class is enough; add an interface only if there is a real second implementation.

```java
package {basePackage}.services;

import {basePackage}.dtos.ProductDto;
import {basePackage}.exceptions.ResourceNotFoundException;
import {basePackage}.mappers.ProductMapper;
import {basePackage}.models.Product;
import {basePackage}.repositories.ProductRepository;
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
```

## 6. REST controller — `controllers/ProductController.java`
- `@RestController` + `@RequestMapping("/api/<plural>")`.
- Only HTTP concerns: `@Valid @RequestBody`, path variables, status codes (`201 Created` + `Location`, `204 No Content`).
- Never injects a repository, never receives or returns an entity, contains no business logic.
- In a monolith with Thymeleaf views, REST controllers go in `controllers/api` and view controllers in
  `controllers/web` (see `thymeleaf-ui.md`).

```java
package {basePackage}.controllers;

import {basePackage}.dtos.ProductDto;
import {basePackage}.services.ProductService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<ProductDto> findAll() {
        return productService.findAll();
    }

    @GetMapping("/{id}")
    public ProductDto findById(@PathVariable Long id) {
        return productService.findById(id);
    }

    @PostMapping
    public ResponseEntity<ProductDto> create(@Valid @RequestBody ProductDto dto) {
        ProductDto created = productService.create(dto);
        return ResponseEntity.created(URI.create("/api/products/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public ProductDto update(@PathVariable Long id, @Valid @RequestBody ProductDto dto) {
        return productService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
```

## 7. Errors — `exceptions/`
Create these once per project (first resource) and reuse them. Errors are returned as RFC 9457 `ProblemDetail`.
Scope the advice to the controllers package so that it does not intercept Thymeleaf view controllers.

```java
package {basePackage}.exceptions;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Object id) {
        super(resource + " not found with id " + id);
    }
}
```

```java
package {basePackage}.exceptions;

import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "{basePackage}.controllers")
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
        Map<String, String> errors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(
                        fe -> fe.getField(),
                        fe -> fe.getDefaultMessage() == null ? "invalid" : fe.getDefaultMessage(),
                        (first, second) -> first));
        problem.setProperty("errors", errors);
        return problem;
    }
}
```

## 8. Checklist for a new or modified resource
- [ ] Entity in `models` with table/column names, audit timestamps, JPA no-arg constructor.
- [ ] Record DTO in `dtos` with validation; no password / audit fields.
- [ ] Mapper with `toDto`, `toEntity` (and `updateEntity` when there is an update endpoint).
- [ ] Repository interface extending `JpaRepository`.
- [ ] Service with transactions, mapper usage, `ResourceNotFoundException`.
- [ ] Controller returning DTOs only, `@Valid` on bodies.
- [ ] When **modifying** a field: update entity, DTO, mapper (all three methods), validations and any template together,
      so the layers never drift apart.
- [ ] `./mvnw -q -DskipTests package` compiles (Windows: `.\mvnw.cmd -q -DskipTests package`).
