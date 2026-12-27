package com.foundry.backend.controller;

import com.foundry.backend.dto.CalculateItemCostRequest;
import com.foundry.backend.dto.CreatePhysicalItemRequest;
import com.foundry.backend.dto.PhysicalItemResponse;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.service.InventoryService;
import com.foundry.backend.service.InvalidStateTransitionException;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PhysicalItemController.class)
@WithMockUser(roles = "OWNER")
class PhysicalItemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService inventoryService;

    @Test
    void shouldFilterItemsByStatus() throws Exception {
        when(inventoryService.listItems(PhysicalItemStatus.AVAILABLE)).thenReturn(List.of(
                sampleItem(PhysicalItemStatus.AVAILABLE, "19.95")));

        mockMvc.perform(get("/api/items").param("status", "AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].itemCode").value("DRG-10-BRZ-0001"))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].listPrice").value(60.00));
    }

    @Test
    void shouldCreatePhysicalItemAndReturn201() throws Exception {
        when(inventoryService.createItem(any(CreatePhysicalItemRequest.class)))
                .thenReturn(sampleItem(PhysicalItemStatus.PRINTING, "19.95"));

        mockMvc.perform(post("/api/items")
                        .with(csrf())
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
                        .with(csrf())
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

    @Test
    void shouldUpdateItemStatus() throws Exception {
        when(inventoryService.updateItemStatus(1L, PhysicalItemStatus.CLEANUP))
                .thenReturn(sampleItem(PhysicalItemStatus.CLEANUP, "19.95"));

        mockMvc.perform(patch("/api/items/1/status")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "CLEANUP" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLEANUP"));
    }

    @Test
    void shouldReturn409ForInvalidStateTransition() throws Exception {
        when(inventoryService.updateItemStatus(1L, PhysicalItemStatus.SOLD))
                .thenThrow(new InvalidStateTransitionException(
                        "Cannot move item DRG-10-BRZ-0001 from PRINTING to SOLD."));

        mockMvc.perform(patch("/api/items/1/status")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "SOLD" }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void shouldReturn404WhenUpdatingMissingItem() throws Exception {
        when(inventoryService.updateItemStatus(999L, PhysicalItemStatus.CLEANUP))
                .thenThrow(new ResourceNotFoundException("Physical item not found: 999"));

        mockMvc.perform(patch("/api/items/999/status")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "CLEANUP" }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldCalculateAndSaveItemCost() throws Exception {
        when(inventoryService.calculateAndSaveProductionCost(eq(1L), any(CalculateItemCostRequest.class)))
                .thenReturn(sampleItem(PhysicalItemStatus.PRINTING, "19.95"));

        mockMvc.perform(post("/api/items/1/cost")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightInGrams": 250,
                                  "pricePerKilogram": 24.00,
                                  "powerInWatts": 200,
                                  "durationInHours": 5,
                                  "pricePerKilowattHour": 0.15,
                                  "laborHours": 0.5,
                                  "laborHourlyRate": 20.00,
                                  "paintVolumeInMilliliters": 50,
                                  "paintPricePerLiter": 40.00,
                                  "boxCost": 1.25,
                                  "paddingCost": 0.40,
                                  "labelCost": 0.15
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productionCost").value(19.95));
    }

    private static PhysicalItemResponse sampleItem(PhysicalItemStatus status, String cost) {
        return new PhysicalItemResponse(
                1L, 1L, "Articulated Dragon", 10, "BRZ",
                "Handpainted Bronze", true, "DRG-10-BRZ-0001",
                status, new BigDecimal(cost), new BigDecimal("60.00"));
    }
}
