package com.cesvasza.chat.claude.springboot.inventarioapp.app.repositories;

import com.cesvasza.chat.claude.springboot.inventarioapp.app.models.Product;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByNameContainingIgnoreCase(String name);
}
