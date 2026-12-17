package com.shopeasy.agent.repository;

import com.shopeasy.agent.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
