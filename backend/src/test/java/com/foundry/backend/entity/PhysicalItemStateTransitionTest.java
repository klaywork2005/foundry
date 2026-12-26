package com.foundry.backend.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PhysicalItemStateTransitionTest {

    @Test
    void shouldAllowFullUnpaintedLifecycleWithoutPrimingOrPainting() {
        PhysicalItem item = createItem(false);

        assertEquals(PhysicalItemStatus.PRINTING, item.getStatus());
        assertTrue(item.canTransitionTo(PhysicalItemStatus.CLEANUP));
        item.setStatus(PhysicalItemStatus.CLEANUP);

        assertTrue(item.canTransitionTo(PhysicalItemStatus.ASSEMBLY));
        item.setStatus(PhysicalItemStatus.ASSEMBLY);

        assertFalse(item.canTransitionTo(PhysicalItemStatus.PRIMING));
        assertFalse(item.canTransitionTo(PhysicalItemStatus.PAINTING));
        assertTrue(item.canTransitionTo(PhysicalItemStatus.AVAILABLE));
        item.setStatus(PhysicalItemStatus.AVAILABLE);

        assertTrue(item.canTransitionTo(PhysicalItemStatus.RESERVED));
        item.setStatus(PhysicalItemStatus.RESERVED);

        assertTrue(item.canTransitionTo(PhysicalItemStatus.SOLD));
        item.setStatus(PhysicalItemStatus.SOLD);

        assertTrue(item.nextAllowedStatus().isEmpty());
        assertFalse(item.canTransitionTo(PhysicalItemStatus.AVAILABLE));
    }

    @Test
    void shouldRequirePrimingAndPaintingForHandpaintedItems() {
        PhysicalItem item = createItem(true);
        item.setStatus(PhysicalItemStatus.CLEANUP);
        item.setStatus(PhysicalItemStatus.ASSEMBLY);

        assertFalse(item.canTransitionTo(PhysicalItemStatus.AVAILABLE));
        assertTrue(item.canTransitionTo(PhysicalItemStatus.PRIMING));
        item.setStatus(PhysicalItemStatus.PRIMING);

        assertFalse(item.canTransitionTo(PhysicalItemStatus.AVAILABLE));
        assertTrue(item.canTransitionTo(PhysicalItemStatus.PAINTING));
        item.setStatus(PhysicalItemStatus.PAINTING);

        assertTrue(item.canTransitionTo(PhysicalItemStatus.AVAILABLE));
    }

    @Test
    void shouldRejectSkippedSteps() {
        PhysicalItem item = createItem(false);

        assertFalse(item.canTransitionTo(PhysicalItemStatus.AVAILABLE));
        assertFalse(item.canTransitionTo(PhysicalItemStatus.SOLD));
        assertFalse(item.canTransitionTo(PhysicalItemStatus.PRINTING));
        assertFalse(item.canTransitionTo(null));
    }

    private static PhysicalItem createItem(boolean handpainted) {
        ProductDesign design = new ProductDesign("DRG", "Articulated Dragon", null);
        ProductSize size = mock(ProductSize.class);
        when(size.getSizeInches()).thenReturn(10);
        when(size.getBasePrice()).thenReturn(new BigDecimal("50.00"));

        ProductFinish finish = mock(ProductFinish.class);
        when(finish.getCode()).thenReturn(handpainted ? "BRZ" : "WHT");
        when(finish.isHandpainted()).thenReturn(handpainted);
        when(finish.getPriceSurcharge()).thenReturn(handpainted ? new BigDecimal("10.00") : BigDecimal.ZERO);

        return new PhysicalItem(design, size, finish, "DRG-10-0001", new BigDecimal("19.95"));
    }
}
