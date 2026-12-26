package com.foundry.backend.service;

import com.foundry.backend.dto.CreateProductDesignRequest;
import com.foundry.backend.dto.DesignVariantResponse;
import com.foundry.backend.dto.ProductDesignResponse;
import com.foundry.backend.entity.ProductDesign;
import com.foundry.backend.entity.ProductFinish;
import com.foundry.backend.entity.ProductSize;
import com.foundry.backend.repository.ProductDesignRepository;
import com.foundry.backend.repository.ProductFinishRepository;
import com.foundry.backend.repository.ProductSizeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogServiceTest {

    private ProductDesignRepository designRepository;
    private ProductSizeRepository sizeRepository;
    private ProductFinishRepository finishRepository;
    private CatalogService catalogService;

    @BeforeEach
    void setUp() {
        designRepository = mock(ProductDesignRepository.class);
        sizeRepository = mock(ProductSizeRepository.class);
        finishRepository = mock(ProductFinishRepository.class);
        catalogService = new CatalogService(designRepository, sizeRepository, finishRepository);
    }

    @Test
    void shouldCreateNormalizedDesign() {
        when(designRepository.existsBySkuPrefix("DRG")).thenReturn(false);
        when(designRepository.save(any(ProductDesign.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProductDesignResponse response = catalogService.createDesign(
                new CreateProductDesignRequest("drg", "Articulated Dragon", "Flexi dragon"));

        assertEquals("DRG", response.skuPrefix());
        assertEquals("Articulated Dragon", response.name());
    }

    @Test
    void shouldRejectDuplicateSkuPrefix() {
        when(designRepository.existsBySkuPrefix("DRG")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () ->
                catalogService.createDesign(new CreateProductDesignRequest("drg", "Dragon", null)));
    }

    @Test
    void shouldBuildSortedVariantMatrixWithHandpaintedSurcharge() {
        ProductDesign design = new ProductDesign("DRG", "Articulated Dragon", null);
        when(designRepository.findById(1L)).thenReturn(Optional.of(design));

        ProductSize size10 = mockSize(10, "50.00");
        ProductSize size6 = mockSize(6, "30.00");
        when(sizeRepository.findAll()).thenReturn(List.of(size10, size6));

        ProductFinish bronze = mockFinish("BRZ", "Handpainted Bronze", true, "10.00");
        ProductFinish white = mockFinish("WHT", "White", false, "0.00");
        when(finishRepository.findAll()).thenReturn(List.of(bronze, white));

        List<DesignVariantResponse> variants = catalogService.getVariantsForDesign(1L);

        assertEquals(4, variants.size());
        assertEquals(6, variants.get(0).sizeInches());
        assertEquals("WHT", variants.get(0).finishCode());
        assertEquals(0, new BigDecimal("30.00").compareTo(variants.get(0).price()));

        assertEquals(10, variants.get(3).sizeInches());
        assertEquals("BRZ", variants.get(3).finishCode());
        assertEquals(0, new BigDecimal("60.00").compareTo(variants.get(3).price()));
    }

    @Test
    void shouldThrowNotFoundForUnknownDesign() {
        when(designRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> catalogService.getVariantsForDesign(99L));
    }

    private static ProductSize mockSize(int inches, String price) {
        ProductSize size = mock(ProductSize.class);
        when(size.getSizeInches()).thenReturn(inches);
        when(size.getBasePrice()).thenReturn(new BigDecimal(price));
        return size;
    }

    private static ProductFinish mockFinish(String code, String name, boolean handpainted, String surcharge) {
        ProductFinish finish = mock(ProductFinish.class);
        when(finish.getCode()).thenReturn(code);
        when(finish.getName()).thenReturn(name);
        when(finish.isHandpainted()).thenReturn(handpainted);
        when(finish.getPriceSurcharge()).thenReturn(new BigDecimal(surcharge));
        return finish;
    }
}
