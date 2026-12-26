package com.foundry.backend.controller;

import com.foundry.backend.dto.CreateProductDesignRequest;
import com.foundry.backend.dto.DesignVariantResponse;
import com.foundry.backend.dto.ProductDesignResponse;
import com.foundry.backend.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/designs")
public class ProductDesignController {

    private final CatalogService catalogService;

    public ProductDesignController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<ProductDesignResponse> listDesigns() {
        return catalogService.listDesigns();
    }

    @PostMapping
    public ResponseEntity<ProductDesignResponse> createDesign(
            @Valid @RequestBody CreateProductDesignRequest request) {
        ProductDesignResponse created = catalogService.createDesign(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}/variants")
    public List<DesignVariantResponse> getVariants(@PathVariable Long id) {
        return catalogService.getVariantsForDesign(id);
    }
}
