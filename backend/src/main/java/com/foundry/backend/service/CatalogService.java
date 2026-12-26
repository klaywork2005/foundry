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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class CatalogService {

    private final ProductDesignRepository designRepository;
    private final ProductSizeRepository sizeRepository;
    private final ProductFinishRepository finishRepository;

    public CatalogService(
            ProductDesignRepository designRepository,
            ProductSizeRepository sizeRepository,
            ProductFinishRepository finishRepository) {
        this.designRepository = designRepository;
        this.sizeRepository = sizeRepository;
        this.finishRepository = finishRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductDesignResponse> listDesigns() {
        return designRepository.findAll().stream()
                .map(ProductDesignResponse::from)
                .toList();
    }

    @Transactional
    public ProductDesignResponse createDesign(CreateProductDesignRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Design request is required");
        }
        String normalizedSku = request.skuPrefix() == null
                ? ""
                : request.skuPrefix().trim().toUpperCase();
        if (!normalizedSku.isEmpty() && designRepository.existsBySkuPrefix(normalizedSku)) {
            throw new DuplicateResourceException("Design with SKU prefix '" + normalizedSku + "' already exists");
        }

        ProductDesign saved = designRepository.save(
                new ProductDesign(request.skuPrefix(), request.name(), request.description()));
        return ProductDesignResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<DesignVariantResponse> getVariantsForDesign(Long designId) {
        ProductDesign design = designRepository.findById(designId)
                .orElseThrow(() -> new ResourceNotFoundException("Product design not found: " + designId));

        List<ProductSize> sizes = sizeRepository.findAll().stream()
                .sorted(Comparator.comparing(ProductSize::getSizeInches))
                .toList();
        List<ProductFinish> finishes = finishRepository.findAll().stream()
                .sorted(Comparator.comparing(ProductFinish::isHandpainted)
                        .thenComparing(ProductFinish::getName))
                .toList();

        List<DesignVariantResponse> variants = new ArrayList<>(sizes.size() * finishes.size());
        for (ProductSize size : sizes) {
            for (ProductFinish finish : finishes) {
                variants.add(new DesignVariantResponse(
                        design.getId(),
                        design.getName(),
                        size.getSizeInches(),
                        finish.getCode(),
                        finish.getName(),
                        finish.isHandpainted(),
                        size.getBasePrice().add(finish.getPriceSurcharge())));
            }
        }
        return variants;
    }
}
