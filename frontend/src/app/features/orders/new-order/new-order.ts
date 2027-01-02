import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { CurrencyPipe } from '@angular/common';
import { InventoryApiService } from '../../../core/services/inventory-api.service';
import { PhysicalItem, extractApiErrorMessage } from '../../../core/models/foundry-api';
import { OrdersApi, OrderInput } from '../orders';

@Component({ imports: [FormsModule, RouterLink, CurrencyPipe], templateUrl: './new-order.html' })
export class NewOrder {
  private router = inject(Router);
  private api = inject(OrdersApi);
  stock = signal<PhysicalItem[]>([]);
  busy = signal(false);
  message = signal('');
  draftKey = 'foundry-draft:' + location.port;
  input: OrderInput = {
    orderNumber: '',
    channel: localStorage.getItem('foundry-channel') || 'Direct',
    physicalItemIds: [],
    details: { payment: 'Unpaid' },
  };
  constructor() {
    const draft = sessionStorage.getItem(this.draftKey);
    if (draft) {
      this.input = JSON.parse(draft);
      this.message.set('Draft restored. Check stock before submitting.');
    }
    inject(InventoryApiService)
      .listItems('AVAILABLE')
      .subscribe({
        next: (items) => {
          this.stock.set(items);
          this.input.physicalItemIds = this.input.physicalItemIds.filter((id) =>
            items.some((i) => i.id === id),
          );
        },
        error: (e) => this.message.set(extractApiErrorMessage(e)),
      });
  }
  toggle(id: number) {
    const ids = this.input.physicalItemIds;
    this.input.physicalItemIds = ids.includes(id) ? ids.filter((x) => x !== id) : [...ids, id];
  }
  get total() {
    return this.stock()
      .filter((i) => this.input.physicalItemIds.includes(i.id))
      .reduce((sum, i) => sum + i.listPrice, 0);
  }
  saveDraft() {
    sessionStorage.setItem(this.draftKey, JSON.stringify(this.input));
    this.message.set('Draft saved in this tab.');
  }
  discard() {
    sessionStorage.removeItem(this.draftKey);
    this.router.navigate(['/orders']);
  }
  create() {
    if (this.busy() || !this.input.physicalItemIds.length) return;
    this.busy.set(true);
    this.api.create(this.input).subscribe({
      next: (o) => {
        sessionStorage.removeItem(this.draftKey);
        this.router.navigate(['/orders', o.id]);
      },
      error: (e) => {
        this.message.set(extractApiErrorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
