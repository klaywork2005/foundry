package com.foundry.backend.service;

import com.foundry.backend.dto.CalculateItemCostRequest;
import com.foundry.backend.dto.CreatePhysicalItemRequest;
import com.foundry.backend.dto.PhysicalItemResponse;
import com.foundry.backend.entity.PhysicalItem;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.entity.ProductDesign;
import com.foundry.backend.entity.ProductFinish;
import com.foundry.backend.entity.ProductSize;
import com.foundry.backend.repository.PhysicalItemRepository;
import com.foundry.backend.repository.ProductDesignRepository;
import com.foundry.backend.repository.ProductFinishRepository;
import com.foundry.backend.repository.ProductSizeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class InventoryService {

    private final PhysicalItemRepository physicalItemRepository;
    private final ProductDesignRepository designRepository;
    private final ProductSizeRepository sizeRepository;
    private final ProductFinishRepository finishRepository;
    private final ProductionCostService productionCostService;

    public InventoryService(
            PhysicalItemRepository physicalItemRepository,
            ProductDesignRepository designRepository,
            ProductSizeRepository sizeRepository,
            ProductFinishRepository finishRepository,
            ProductionCostService productionCostService) {
        this.physicalItemRepository = physicalItemRepository;
        this.designRepository = designRepository;
        this.sizeRepository = sizeRepository;
        this.finishRepository = finishRepository;
        this.productionCostService = productionCostService;
    }

    @Transactional(readOnly = true)
    public List<PhysicalItemResponse> listItems(PhysicalItemStatus status) {
        List<PhysicalItem> items = status == null
                ? physicalItemRepository.findAll()
                : physicalItemRepository.findByStatus(status);
        return items.stream()
                .map(PhysicalItemResponse::from)
                .toList();
    }

    @Transactional
    public PhysicalItemResponse createItem(CreatePhysicalItemRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Physical item request is required");
        }
        String normalizedCode = request.itemCode() == null
                ? ""
                : request.itemCode().trim().toUpperCase();
        if (!normalizedCode.isEmpty() && physicalItemRepository.existsByItemCode(normalizedCode)) {
            throw new DuplicateResourceException("Physical item with code '" + normalizedCode + "' already exists");
        }
        if (request.designId() == null) {
            throw new IllegalArgumentException("Design ID is required");
        }
        if (request.sizeInches() == null) {
            throw new IllegalArgumentException("Size in inches is required");
        }
        if (request.finishCode() == null || request.finishCode().isBlank()) {
            throw new IllegalArgumentException("Finish code is required");
        }

        ProductDesign design = designRepository.findById(request.designId())
                .orElseThrow(() -> new ResourceNotFoundException("Product design not found: " + request.designId()));
        ProductSize size = sizeRepository.findBySizeInches(request.sizeInches())
                .orElseThrow(() -> new ResourceNotFoundException("Product size not found: " + request.sizeInches()));
        String finishCode = request.finishCode().trim().toUpperCase();
        ProductFinish finish = finishRepository.findByCode(finishCode)
                .orElseThrow(() -> new ResourceNotFoundException("Product finish not found: " + finishCode));

        PhysicalItem saved = physicalItemRepository.save(
                new PhysicalItem(design, size, finish, request.itemCode(), request.productionCost()));
        return PhysicalItemResponse.from(saved);
    }

    @Transactional
    public PhysicalItemResponse updateItemStatus(Long itemId, PhysicalItemStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Status is required");
        }
        PhysicalItem item = physicalItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Physical item not found: " + itemId));

        if (newStatus == PhysicalItemStatus.RESERVED || newStatus == PhysicalItemStatus.SOLD) {
            throw new InvalidStateTransitionException("Use an order to reserve or sell inventory.");
        }
        if (!item.canTransitionTo(newStatus)) {
            String nextHint = item.nextAllowedStatus()
                    .map(s -> " Next allowed status is " + s + ".")
                    .orElse(" Item is already in terminal status " + item.getStatus() + ".");
            throw new InvalidStateTransitionException(
                    "Cannot move item " + item.getItemCode() + " from " + item.getStatus()
                            + " to " + newStatus + "." + nextHint);
        }

        item.setStatus(newStatus);
        return PhysicalItemResponse.from(physicalItemRepository.save(item));
    }

    @Transactional
    public PhysicalItemResponse calculateAndSaveProductionCost(
            Long itemId, CalculateItemCostRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Cost request is required");
        }
        PhysicalItem item = physicalItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Physical item not found: " + itemId));

        BigDecimal totalCost = productionCostService.calculateProductionCost(request.toProductionCostInput());
        item.setProductionCost(totalCost);
        return PhysicalItemResponse.from(physicalItemRepository.save(item));
    }
}
