package com.foundry.backend.repository;

import com.foundry.backend.entity.ProductSize;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProductSizeRepository extends JpaRepository<ProductSize, Long> {

    Optional<ProductSize> findBySizeInches(Integer sizeInches);
}
