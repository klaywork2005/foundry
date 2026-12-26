package com.foundry.backend.repository;

import com.foundry.backend.entity.ProductFinish;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProductFinishRepository extends JpaRepository<ProductFinish, Long> {

    Optional<ProductFinish> findByCode(String code);
}
