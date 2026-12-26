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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class FoundryPersistenceIntegrationTest {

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
        assertEquals(0, new BigDecimal("100.00").compareTo(thirteenInch.getBasePrice()));
    }

    @Test
    void shouldLoadSeededFinishesAndHandpaintedSurcharge() {
        List<ProductFinish> finishes = finishRepository.findAll();
        assertEquals(5, finishes.size());

        ProductFinish white = finishRepository.findByCode("WHT").orElseThrow();
        assertFalse(white.isHandpainted());
        assertEquals(0, BigDecimal.ZERO.compareTo(white.getPriceSurcharge()));

        ProductFinish bronze = finishRepository.findByCode("BRZ").orElseThrow();
        assertTrue(bronze.isHandpainted());
        assertEquals(0, new BigDecimal("10.00").compareTo(bronze.getPriceSurcharge()));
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
        assertEquals(0, new BigDecimal("60.00").compareTo(item.getListPrice()));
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
