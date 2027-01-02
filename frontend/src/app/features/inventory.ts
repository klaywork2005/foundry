import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Order, OrdersApi } from './orders/orders';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { CatalogApiService } from '../core/services/catalog-api.service';
import { InventoryApiService } from '../core/services/inventory-api.service';
import {
  ProductDesign,
  PhysicalItem,
  DesignVariant,
  extractApiErrorMessage,
} from '../core/models/foundry-api';

@Component({ imports: [FormsModule, CurrencyPipe, RouterLink], templateUrl: './inventory.html' })
export class Inventory {
  private catalog = inject(CatalogApiService);
  private inventory = inject(InventoryApiService);
  private http = inject(HttpClient);
  production = inject(ActivatedRoute).snapshot.data['production'];
  designs = signal<ProductDesign[]>([]);
  variants = signal<DesignVariant[]>([]);
  items = signal<PhysicalItem[]>([]);
  message = signal('');
  busy = signal(false);
  designId = 0;
  variant?: DesignVariant;
  code = '';
  price: number | null = null;
  search = '';
  selected?: PhysicalItem;
  costs: Record<string, number> = {
    weightInGrams: 0,
    pricePerKilogram: 0,
    powerInWatts: 0,
    durationInHours: 0,
    pricePerKilowattHour: 0,
    laborHours: 0,
    laborHourlyRate: 0,
    paintVolumeInMilliliters: 0,
    paintPricePerLiter: 0,
    boxCost: 0,
    paddingCost: 0,
    labelCost: 0,
  };
  keys = Object.keys(this.costs);
  label(key: string) {
    return key.replace(/[A-Z]/g, (c) => ' ' + c.toLowerCase());
  }
  jobs = signal<Order[]>([]);
  constructor() {
    if (this.production) {
      inject(OrdersApi)
        .list()
        .subscribe({
          next: (orders) => this.jobs.set(orders.filter((order) => order.status === 'IN_PROGRESS')),
          error: (e) => this.fail(e),
        });
    }
    this.catalog
      .listDesigns()
      .subscribe({ next: (d) => this.designs.set(d), error: (e) => this.fail(e) });
    this.inventory
      .listItems()
      .subscribe({ next: (i) => this.items.set(i), error: (e) => this.fail(e) });
  }
  fail(e: unknown) {
    this.message.set(extractApiErrorMessage(e));
    this.busy.set(false);
  }
  loadVariants() {
    this.variant = undefined;
    this.variants.set([]);
    const id = this.designId;
    this.catalog.getVariants(id).subscribe({
      next: (v) => {
        if (id === this.designId) this.variants.set(v);
      },
      error: (e) => this.fail(e),
    });
  }
  next(i: PhysicalItem) {
    switch (i.status) {
      case 'PRINTING':
        return 'CLEANUP';
      case 'CLEANUP':
        return 'ASSEMBLY';
      case 'ASSEMBLY':
        return i.handpainted ? 'PRIMING' : 'AVAILABLE';
      case 'PRIMING':
        return 'PAINTING';
      case 'PAINTING':
        return 'AVAILABLE';
      default:
        return '';
    }
  }
  get visible() {
    return this.items().filter(
      (i) =>
        (!this.production || this.next(i)) &&
        [i.itemCode, i.designName, i.status, i.finishName]
          .join(' ')
          .toLowerCase()
          .includes(this.search.toLowerCase()),
    );
  }
  save(request: Observable<PhysicalItem>) {
    if (this.busy()) return;
    this.busy.set(true);
    request.subscribe({
      next: (item) => {
        this.items.update((list) => [item, ...list.filter((i) => i.id !== item.id)]);
        this.message.set(item.itemCode + ' · ' + item.status);
        this.code = '';
        this.selected = undefined;
        this.busy.set(false);
      },
      error: (e) => this.fail(e),
    });
  }
  create() {
    if (this.variant && this.code.trim())
      this.save(
        this.inventory.createItem({
          designId: this.designId,
          sizeInches: this.variant.sizeInches,
          finishCode: this.variant.finishCode,
          itemCode: this.code.trim(),
          productionCost: this.price,
        }),
      );
  }
  advance(item: PhysicalItem) {
    this.save(
      this.http.patch<PhysicalItem>('/api/items/' + item.id + '/status', {
        status: this.next(item),
      }),
    );
  }
  calculate(item: PhysicalItem) {
    this.save(this.http.post<PhysicalItem>('/api/items/' + item.id + '/cost', this.costs));
  }
}
