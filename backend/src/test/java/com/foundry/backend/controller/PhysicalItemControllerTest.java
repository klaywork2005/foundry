package com.foundry.backend.controller;

import com.foundry.backend.dto.CreatePhysicalItemRequest;
import com.foundry.backend.dto.PhysicalItemResponse;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.service.InventoryService;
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

@WebMvcTest(PhysicalItemController.class)
class PhysicalItemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService inventoryService;

    @Test
    void shouldFilterItemsByStatus() throws Exception {
        when(inventoryService.listItems(PhysicalItemStatus.AVAILABLE)).thenReturn(List.of(
                new PhysicalItemResponse(1L, 1L, "Articulated Dragon", 10, "BRZ",
                        "Handpainted Bronze", true, "DRG-10-BRZ-0001",
                        PhysicalItemStatus.AVAILABLE, new BigDecimal("19.95"), new BigDecimal("60.00"))));

        mockMvc.perform(get("/api/items").param("status", "AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].itemCode").value("DRG-10-BRZ-0001"))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].listPrice").value(60.00));
    }

    @Test
    void shouldCreatePhysicalItemAndReturn201() throws Exception {
        when(inventoryService.createItem(any(CreatePhysicalItemRequest.class))).thenReturn(
                new PhysicalItemResponse(1L, 1L, "Articulated Dragon", 10, "BRZ",
                        "Handpainted Bronze", true, "DRG-10-BRZ-0001",
                        PhysicalItemStatus.PRINTING, new BigDecimal("19.95"), new BigDecimal("60.00")));

        mockMvc.perform(post("/api/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "designId": 1,
                                  "sizeInches": 10,
                                  "finishCode": "BRZ",
                                  "itemCode": "DRG-10-BRZ-0001",
                                  "productionCost": 19.95
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemCode").value("DRG-10-BRZ-0001"))
                .andExpect(jsonPath("$.listPrice").value(60.00));
    }

    @Test
    void shouldReturn400WhenPhysicalItemRequestIsInvalid() throws Exception {
        mockMvc.perform(post("/api/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "designId": null,
                                  "sizeInches": 0,
                                  "finishCode": "BRZ",
                                  "itemCode": "DRG-10-BRZ-0001",
                                  "productionCost": -5.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.designId").exists())
                .andExpect(jsonPath("$.fieldErrors.sizeInches").exists())
                .andExpect(jsonPath("$.fieldErrors.productionCost").exists());
    }
}
