package com.foundry.backend;

import com.foundry.backend.dto.CreateOrderRequest;
import com.foundry.backend.dto.OrderDetails;
import com.foundry.backend.entity.*;
import com.foundry.backend.repository.*;
import com.foundry.backend.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class FulfillmentIT {
    @Autowired OrderService orders;
    @Autowired PhysicalItemRepository inventory;
    @Autowired ProductDesignRepository designs;
    @Autowired ProductSizeRepository sizes;
    @Autowired ProductFinishRepository finishes;
    @Autowired jakarta.persistence.EntityManager database;

    @Test
    void cancelledStockCanBeResoldAndShippedWithoutLosingHistory() {
        var design = designs.save(new ProductDesign("FUL", "Planter", null));
        var unit = new PhysicalItem(design, sizes.findBySizeInches(10).orElseThrow(),
                finishes.findByCode("WHT").orElseThrow(), "FUL-01", BigDecimal.TEN);
        unit.setStatus(PhysicalItemStatus.AVAILABLE);
        inventory.saveAndFlush(unit);
        var ids = List.of(unit.getId());
        var first = orders.createOrder(new CreateOrderRequest("FIRST", "Direct", ids));
        orders.updateOrderStatus(first.id(), OrderStatus.CANCELLED);
        database.flush();
        database.clear();

        var second = orders.createOrder(new CreateOrderRequest("SECOND", "Direct", ids));
        orders.updateOrderStatus(second.id(), OrderStatus.IN_PROGRESS);
        orders.updateOrderStatus(second.id(), OrderStatus.READY_TO_SHIP);
        var shipping = new OrderDetails("Test customer", null, null, LocalDate.now(), "Paid",
                null, "Tray A", "Local", null, "TEST-42", "Small box", LocalDate.now(), "A", "PLA", 1, 100, true);
        orders.saveDetails(second.id(), shipping, OrderStatus.SHIPPED);
        database.flush();
        database.clear();

        assertThat(orders.getOrder(first.id()).items()).hasSize(1);
        var result = orders.getOrder(second.id());
        assertThat(result.details()).isEqualTo(shipping);
        assertThat(result.history()).contains("NEW", "IN_PROGRESS", "READY_TO_SHIP", "SHIPPED");
        assertThat(inventory.findById(unit.getId()).orElseThrow().getStatus()).isEqualTo(PhysicalItemStatus.SOLD);
    }
}
