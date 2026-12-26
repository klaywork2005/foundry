package com.foundry.backend.controller;

import com.foundry.backend.dto.CalculateItemCostRequest;
import com.foundry.backend.dto.CreatePhysicalItemRequest;
import com.foundry.backend.dto.PhysicalItemResponse;
import com.foundry.backend.dto.UpdateItemStatusRequest;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/items")
public class PhysicalItemController {

    private final InventoryService inventoryService;

    public PhysicalItemController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public List<PhysicalItemResponse> listItems(
            @RequestParam(required = false) PhysicalItemStatus status) {
        return inventoryService.listItems(status);
    }

    @PostMapping
    public ResponseEntity<PhysicalItemResponse> createItem(
            @Valid @RequestBody CreatePhysicalItemRequest request) {
        PhysicalItemResponse created = inventoryService.createItem(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{id}/status")
    public PhysicalItemResponse updateItemStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateItemStatusRequest request) {
        return inventoryService.updateItemStatus(id, request.status());
    }

    @PostMapping("/{id}/cost")
    public PhysicalItemResponse calculateItemCost(
            @PathVariable Long id,
            @Valid @RequestBody CalculateItemCostRequest request) {
        return inventoryService.calculateAndSaveProductionCost(id, request);
    }
}
