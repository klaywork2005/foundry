import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { ThemeService } from '../core/services/theme.service';
import { OrdersApi, OrderInput } from './orders/orders';
import { InventoryApiService } from '../core/services/inventory-api.service';
import { extractApiErrorMessage } from '../core/models/foundry-api';
@Component({ imports: [FormsModule, RouterLink], templateUrl: './preferences.html' })
export class Preferences {
  theme = inject(ThemeService);
  connections = inject(ActivatedRoute).snapshot.data['connections'];
  private orders = inject(OrdersApi);
  private inventory = inject(InventoryApiService);
  shop = localStorage.getItem('foundry-shop') || 'Foundry';
  channel = localStorage.getItem('foundry-channel') || 'Direct';
  message = signal('');
  busy = signal(false);
  example = JSON.stringify(
    {
      orderNumber: 'PO-210',
      channel: 'Direct',
      itemCodes: ['DRG-001'],
      details: { customer: 'Example' },
    },
    null,
    2,
  );
  draft = signal<OrderInput | null>(null);
  save() {
    localStorage.setItem('foundry-shop', this.shop.trim() || 'Foundry');
    localStorage.setItem('foundry-channel', this.channel.trim() || 'Direct');
    this.message.set('Saved on this browser.');
  }
  download(name: string, data: unknown) {
    const url = URL.createObjectURL(
      new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' }),
    );
    const link = document.createElement('a');
    link.href = url;
    link.download = name + '.json';
    link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
  fail(e: unknown) {
    this.busy.set(false);
    this.message.set(extractApiErrorMessage(e));
  }
  exportOrders() {
    this.orders
      .list()
      .subscribe({ next: (list) => this.download('orders', list), error: (e) => this.fail(e) });
  }
  exportStock() {
    this.inventory
      .listItems()
      .subscribe({ next: (list) => this.download('inventory', list), error: (e) => this.fail(e) });
  }
  async read(event: Event) {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) return;
    this.draft.set(null);
    this.message.set('');
    try {
      if (file.size > 100000) throw Error();
      const data = JSON.parse(await file.text());
      const codes: string[] = data.itemCodes;
      if (
        typeof data.orderNumber !== 'string' ||
        typeof data.channel !== 'string' ||
        !Array.isArray(codes) ||
        !codes.length ||
        codes.some((c) => typeof c !== 'string')
      )
        throw Error();
      this.inventory.listItems('AVAILABLE').subscribe({
        next: (items) => {
          const chosen = items.filter((i) => codes.includes(i.itemCode));
          if (chosen.length !== codes.length) {
            this.message.set('Each code must identify a different available unit.');
            return;
          }
          this.draft.set({
            orderNumber: data.orderNumber,
            channel: data.channel,
            details: data.details || {},
            physicalItemIds: chosen.map((i) => i.id),
          });
        },
        error: (e) => this.fail(e),
      });
    } catch {
      this.message.set('Choose a JSON order under 100 KB matching the example.');
    }
  }
  importOrder() {
    const input = this.draft();
    if (!input || this.busy()) return;
    this.busy.set(true);
    this.orders.create(input).subscribe({
      next: (o) => {
        this.busy.set(false);
        this.message.set('Created ' + o.orderNumber);
        this.draft.set(null);
      },
      error: (e) => this.fail(e),
    });
  }
}
