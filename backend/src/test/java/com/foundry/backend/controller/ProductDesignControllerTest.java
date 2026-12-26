package com.foundry.backend.controller;

import com.foundry.backend.dto.CreateProductDesignRequest;
import com.foundry.backend.dto.DesignVariantResponse;
import com.foundry.backend.dto.ProductDesignResponse;
import com.foundry.backend.service.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductDesignController.class)
class ProductDesignControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogService catalogService;

    @Test
    void shouldListProductDesigns() throws Exception {
        when(catalogService.listDesigns()).thenReturn(List.of(
                new ProductDesignResponse(1L, "DRG", "Articulated Dragon", "Flexi", true)));

        mockMvc.perform(get("/api/designs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].skuPrefix").value("DRG"))
                .andExpect(jsonPath("$[0].name").value("Articulated Dragon"));
    }

    @Test
    void shouldCreateProductDesignAndReturn201() throws Exception {
        when(catalogService.createDesign(any(CreateProductDesignRequest.class))).thenReturn(
                new ProductDesignResponse(1L, "DRG", "Articulated Dragon", "Flexi", true));

        mockMvc.perform(post("/api/designs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skuPrefix": "drg",
                                  "name": "Articulated Dragon",
                                  "description": "Flexi"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.skuPrefix").value("DRG"));
    }

    @Test
    void shouldReturnVariantsForDesign() throws Exception {
        when(catalogService.getVariantsForDesign(1L)).thenReturn(List.of(
                new DesignVariantResponse(1L, "Articulated Dragon", 10, "BRZ",
                        "Handpainted Bronze", true, new BigDecimal("60.00"))));

        mockMvc.perform(get("/api/designs/1/variants"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sizeInches").value(10))
                .andExpect(jsonPath("$[0].finishCode").value("BRZ"))
                .andExpect(jsonPath("$[0].handpainted").value(true))
                .andExpect(jsonPath("$[0].price").value(60.00));
    }
}
