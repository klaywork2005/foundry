import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import {
  DesignVariant,
  PhysicalItem,
  ProductDesign,
  extractApiErrorMessage,
} from '../../core/models/foundry-api';
import { CatalogApiService } from '../../core/services/catalog-api.service';
import { InventoryApiService } from '../../core/services/inventory-api.service';

@Component({
  selector: 'app-products',
  imports: [CurrencyPipe],
  templateUrl: './products.html',
  styleUrl: './products.scss',
})
export class Products implements OnInit {
  private readonly catalogApi = inject(CatalogApiService);
  private readonly inventoryApi = inject(InventoryApiService);

  protected readonly designs = signal<ProductDesign[]>([]);
  protected readonly selectedDesign = signal<ProductDesign | null>(null);
  protected readonly variants = signal<DesignVariant[]>([]);
  protected readonly items = signal<PhysicalItem[]>([]);

  protected readonly loadingDesigns = signal(true);
  protected readonly loadingVariants = signal(false);
  protected readonly loadingItems = signal(true);

  protected readonly designsError = signal<string | null>(null);
  protected readonly variantsError = signal<string | null>(null);
  protected readonly itemsError = signal<string | null>(null);

  ngOnInit(): void {
    this.loadCatalog();
    this.loadItems();
  }

  protected loadCatalog(): void {
    this.loadingDesigns.set(true);
    this.designsError.set(null);

    this.catalogApi.listDesigns().subscribe({
      next: (designs) => {
        this.designs.set(designs);
        this.loadingDesigns.set(false);
        if (designs.length > 0) {
          this.selectDesign(designs[0]);
        } else {
          this.selectedDesign.set(null);
          this.variants.set([]);
        }
      },
      error: (err) => {
        this.designsError.set(extractApiErrorMessage(err));
        this.loadingDesigns.set(false);
      },
    });
  }

  protected selectDesign(design: ProductDesign): void {
    this.selectedDesign.set(design);
    this.loadingVariants.set(true);
    this.variantsError.set(null);

    this.catalogApi.getVariants(design.id).subscribe({
      next: (variants) => {
        this.variants.set(variants);
        this.loadingVariants.set(false);
      },
      error: (err) => {
        this.variantsError.set(extractApiErrorMessage(err));
        this.loadingVariants.set(false);
      },
    });
  }

  protected loadItems(): void {
    this.loadingItems.set(true);
    this.itemsError.set(null);

    this.inventoryApi.listItems().subscribe({
      next: (items) => {
        this.items.set(items);
        this.loadingItems.set(false);
      },
      error: (err) => {
        this.itemsError.set(extractApiErrorMessage(err));
        this.loadingItems.set(false);
      },
    });
  }
}
