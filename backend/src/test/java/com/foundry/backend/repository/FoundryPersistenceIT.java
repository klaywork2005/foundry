package com.foundry.backend.repository;

import com.foundry.backend.entity.PhysicalItem;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.entity.ProductDesign;
import com.foundry.backend.entity.ProductFinish;
import com.foundry.backend.entity.ProductSize;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class FoundryPersistenceIT {

    @Autowired
    private ProductDesignRepository designRepository;

    @Autowired
    private ProductSizeRepository sizeRepository;

    @Autowired
    private ProductFinishRepository finishRepository;

    @Autowired
    private PhysicalItemRepository physicalItemRepository;

    @Test
    void shouldLoadSeededSizesAndPrices() {
        List<ProductSize> sizes = sizeRepository.findAll();
        assertEquals(5, sizes.size());

        ProductSize thirteenInch = sizeRepository.findBySizeInches(13).orElseThrow();
        assertThat(thirteenInch.getBasePrice()).as("13-inch base price").isEqualByComparingTo("100.00");
    }

    @Test
    void shouldLoadSeededFinishesAndHandpaintedSurcharge() {
        List<ProductFinish> finishes = finishRepository.findAll();
        assertEquals(5, finishes.size());

        ProductFinish white = finishRepository.findByCode("WHT").orElseThrow();
        assertFalse(white.isHandpainted());
        assertThat(white.getPriceSurcharge()).as("White surcharge").isEqualByComparingTo("0.00");

        ProductFinish bronze = finishRepository.findByCode("BRZ").orElseThrow();
        assertTrue(bronze.isHandpainted());
        assertThat(bronze.getPriceSurcharge()).as("Bronze surcharge").isEqualByComparingTo("10.00");
    }

    @Test
    void shouldSaveAndQueryProductDesignAndPhysicalItem() {
        ProductDesign design = designRepository.saveAndFlush(
                new ProductDesign("tst", "Test Dragon", "Integration test model"));
        assertNotNull(design.getId());
        assertEquals("TST", design.getSkuPrefix());
        assertTrue(designRepository.findBySkuPrefix("TST").isPresent());

        ProductSize tenInch = sizeRepository.findBySizeInches(10).orElseThrow();
        ProductFinish bronze = finishRepository.findByCode("BRZ").orElseThrow();

        PhysicalItem item = physicalItemRepository.saveAndFlush(
                new PhysicalItem(design, tenInch, bronze, "TST-10-BRZ-0001", new BigDecimal("19.95")));

        assertNotNull(item.getId());
        assertEquals(PhysicalItemStatus.PRINTING, item.getStatus());
        assertThat(item.getListPrice()).as("10-inch bronze price").isEqualByComparingTo("60.00");
        assertTrue(physicalItemRepository.findByItemCode("TST-10-BRZ-0001").isPresent());
        assertEquals(1, physicalItemRepository.findByDesignId(design.getId()).size());
    }

    @Test
    void shouldRejectDuplicatePhysicalItemCode() {
        ProductDesign design = designRepository.saveAndFlush(
                new ProductDesign("dup", "Duplicate Check", null));
        ProductSize sixInch = sizeRepository.findBySizeInches(6).orElseThrow();
        ProductFinish white = finishRepository.findByCode("WHT").orElseThrow();

        physicalItemRepository.saveAndFlush(
                new PhysicalItem(design, sixInch, white, "DUP-06-WHT-0001", new BigDecimal("12.00")));

        assertThrows(DataIntegrityViolationException.class, () ->
                physicalItemRepository.saveAndFlush(
                        new PhysicalItem(design, sixInch, white, "DUP-06-WHT-0001", new BigDecimal("12.00"))));
    }
}
