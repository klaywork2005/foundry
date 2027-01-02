import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CurrencyPipe, PercentPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { OrdersApi, Order, statuses } from './orders/orders';
import { InventoryApiService } from '../core/services/inventory-api.service';
import { PhysicalItem, extractApiErrorMessage } from '../core/models/foundry-api';
@Component({
  imports: [RouterLink, CurrencyPipe, PercentPipe, FormsModule],
  templateUrl: './reports.html',
})
export class Reports {
  stats = inject(ActivatedRoute).snapshot.data['stats'];
  orders = signal<Order[]>([]);
  stock = signal<PhysicalItem[]>([]);
  error = signal('');
  statuses = statuses;
  channel = '';
  from = '';
  until = '';
  channels: string[] = [];
  constructor() {
    inject(OrdersApi)
      .list()
      .subscribe({
        next: (list) => {
          this.orders.set(list.sort((a, b) => b.id - a.id));
          this.channels = [...new Set(list.map((o) => o.channel))];
        },
        error: (e) => this.error.set(extractApiErrorMessage(e)),
      });
    inject(InventoryApiService)
      .listItems()
      .subscribe({
        next: (i) => this.stock.set(i),
        error: (e) => this.error.set(extractApiErrorMessage(e)),
      });
  }
  get filtered() {
    return this.orders().filter((o) => {
      const date = o.orderedAt?.slice(0, 10) || '';
      return (
        (!this.channel || o.channel === this.channel) &&
        (!this.from || date >= this.from) &&
        (!this.until || date <= this.until)
      );
    });
  }
  count(status: string) {
    return this.filtered.filter((o) => o.status === status).length;
  }
  get sales() {
    return this.filtered.filter((o) => o.status !== 'CANCELLED');
  }
  get revenue() {
    return this.sales.reduce((sum, o) => sum + o.totalAmount, 0);
  }
  get units() {
    return this.sales.flatMap((o) => o.items);
  }
  get costs() {
    const costs = new Map(this.stock().map((i) => [i.id, i.productionCost]));
    return this.units.map((i) => costs.get(i.physicalItemId));
  }
  get missing() {
    return this.costs.filter((cost) => cost == null).length;
  }
  get profit() {
    return this.revenue - this.costs.reduce<number>((sum, c) => sum + (c || 0), 0);
  }
}
