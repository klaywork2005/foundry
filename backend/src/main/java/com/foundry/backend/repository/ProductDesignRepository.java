package com.foundry.backend.repository;

import com.foundry.backend.entity.ProductDesign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductDesignRepository extends JpaRepository<ProductDesign, Long> {

    Optional<ProductDesign> findBySkuPrefix(String skuPrefix);

    List<ProductDesign> findByActiveTrue();

    boolean existsBySkuPrefix(String skuPrefix);
}
