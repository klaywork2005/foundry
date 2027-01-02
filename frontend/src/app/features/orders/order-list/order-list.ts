import { Component, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { OrdersApi, Order, statuses } from '../orders';
import { extractApiErrorMessage } from '../../../core/models/foundry-api';

@Component({ imports: [FormsModule, RouterLink, CurrencyPipe], templateUrl: './order-list.html' })
export class OrderList {
  private api = inject(OrdersApi);
  orders = signal<Order[]>([]);
  error = signal('');
  loading = signal(false);
  statuses = statuses;
  search = '';
  channel = '';
  status = '';
  channels: string[] = [];
  constructor() {
    this.load();
  }
  load() {
    this.loading.set(true);
    this.error.set('');
    this.api.list().subscribe({
      next: (orders) => {
        this.orders.set(orders.sort((a, b) => b.id - a.id));
        this.channels = [...new Set(orders.map((o) => o.channel))];
        this.loading.set(false);
      },
      error: (e) => {
        this.loading.set(false);
        this.error.set(extractApiErrorMessage(e));
      },
    });
  }
  get filtered() {
    return this.orders().filter((o) => {
      const text = [
        o.orderNumber,
        o.details?.customer,
        ...o.items.map((i) => i.designName + ' ' + i.itemCode),
      ].join(' ');
      return (
        (!this.channel || o.channel === this.channel) &&
        (!this.status || o.status === this.status) &&
        text.toLowerCase().includes(this.search.toLowerCase().trim())
      );
    });
  }
}
