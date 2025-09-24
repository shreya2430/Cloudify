package com.cloud.computing.repository;

import com.cloud.computing.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    boolean existsBySkuIgnoreCase(String sku);
    Optional<Product> findBySkuIgnoreCase(String sku);
    List<Product> findByOwnerUserId(Long ownerUserId);
    boolean existsByIdAndOwnerUserId(Long id, Long ownerUserId);
}