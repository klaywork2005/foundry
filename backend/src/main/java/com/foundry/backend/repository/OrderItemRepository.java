package com.foundry.backend.repository;

import com.foundry.backend.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    boolean existsByPhysicalItemId(Long physicalItemId);
}
