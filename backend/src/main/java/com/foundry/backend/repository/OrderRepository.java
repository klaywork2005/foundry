package com.foundry.backend.repository;

import com.foundry.backend.entity.Order;
import com.foundry.backend.entity.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByOrderNumber(String orderNumber);

    boolean existsByOrderNumber(String orderNumber);

    long countByStatusIn(Collection<OrderStatus> statuses);

    List<Order> findTop5ByOrderByOrderedAtDesc();
}
