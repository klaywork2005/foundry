package com.foundry.backend.controller;

import com.foundry.backend.dto.CreateProductDesignRequest;
import com.foundry.backend.dto.DesignVariantResponse;
import com.foundry.backend.dto.ProductDesignResponse;
import com.foundry.backend.service.CatalogService;
import com.foundry.backend.service.DuplicateResourceException;
import com.foundry.backend.service.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductDesignController.class)
@WithMockUser(roles = "OWNER")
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
                        .with(csrf())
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

    @Test
    void shouldReturn400WhenDesignRequestIsInvalid() throws Exception {
        mockMvc.perform(post("/api/designs")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skuPrefix": "",
                                  "name": "   "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.skuPrefix").exists())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void shouldReturn404WhenDesignDoesNotExist() throws Exception {
        when(catalogService.getVariantsForDesign(999L))
                .thenThrow(new ResourceNotFoundException("Product design not found: 999"));

        mockMvc.perform(get("/api/designs/999/variants"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Product design not found: 999"));
    }

    @Test
    void shouldReturn409WhenSkuPrefixAlreadyExists() throws Exception {
        when(catalogService.createDesign(any(CreateProductDesignRequest.class)))
                .thenThrow(new DuplicateResourceException("Design with SKU prefix 'DRG' already exists"));

        mockMvc.perform(post("/api/designs")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skuPrefix": "DRG",
                                  "name": "Articulated Dragon"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Design with SKU prefix 'DRG' already exists"));
    }
}
