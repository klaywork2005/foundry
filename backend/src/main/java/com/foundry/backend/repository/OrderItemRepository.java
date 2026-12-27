package com.foundry.backend.repository;

import com.foundry.backend.entity.OrderItem;
import com.foundry.backend.entity.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    boolean existsByPhysicalItemId(Long physicalItemId);

    @Query("""
            SELECT COALESCE(SUM(oi.unitPrice), 0)
            FROM OrderItem oi
            WHERE oi.order.status <> :excludedStatus
            """)
    BigDecimal sumRevenueExcludingStatus(@Param("excludedStatus") OrderStatus excludedStatus);

    @Query("""
            SELECT COALESCE(SUM(oi.physicalItem.productionCost), 0)
            FROM OrderItem oi
            WHERE oi.order.status <> :excludedStatus
              AND oi.physicalItem.productionCost IS NOT NULL
            """)
    BigDecimal sumProductionCostExcludingStatus(@Param("excludedStatus") OrderStatus excludedStatus);
}
