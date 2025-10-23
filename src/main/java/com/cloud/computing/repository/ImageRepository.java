package com.cloud.computing.repository;

import com.cloud.computing.entity.Image;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ImageRepository extends JpaRepository<Image, Long> {
    List<Image> findByProductId(Long productId);
    Optional<Image> findByIdAndProductId(Long imageId, Long productId);
    List<Image> findByProductIdAndUserId(Long productId, Long userId);
}