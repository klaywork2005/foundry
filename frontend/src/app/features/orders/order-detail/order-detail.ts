import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CurrencyPipe } from '@angular/common';
import { Observable, switchMap, of, catchError } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Details, Order, OrdersApi } from '../orders';
import { extractApiErrorMessage } from '../../../core/models/foundry-api';

@Component({ imports: [FormsModule, RouterLink, CurrencyPipe], templateUrl: './order-detail.html' })
export class OrderDetail {
  private api = inject(OrdersApi);
  private route = inject(ActivatedRoute);
  mode = this.route.snapshot.data['mode'] || 'detail';
  order = signal<Order | null>(null);
  details: Details = {};
  message = signal('');
  busy = signal(false);
  shop = localStorage.getItem('foundry-shop') || 'Foundry';
  packed = new Set<number>();
  constructor() {
    this.route.paramMap
      .pipe(
        switchMap((params) => {
          this.order.set(null);
          this.message.set('');
          this.packed.clear();
          const id = Number(params.get('id'));
          if (!id) {
            this.message.set('Order not found');
            return of(null);
          }
          return this.api.get(id).pipe(
            catchError((e) => {
              this.message.set(extractApiErrorMessage(e));
              return of(null);
            }),
          );
        }),
        takeUntilDestroyed(),
      )
      .subscribe((order) => {
        this.order.set(order);
        this.details = { ...order?.details };
      });
  }
  run(request: Observable<Order>, notice: string) {
    if (this.busy()) return;
    this.busy.set(true);
    request.subscribe({
      next: (o) => {
        this.order.set(o);
        this.details = { ...o.details };
        this.message.set(notice);
        this.busy.set(false);
      },
      error: (e) => {
        this.message.set(extractApiErrorMessage(e));
        this.busy.set(false);
      },
    });
  }
  transition(o: Order, status: string) {
    if (status === 'CANCELLED' && !confirm('Cancel this order and release all reserved units?'))
      return;
    this.run(this.api.save(o.id, this.details, status), 'Order updated');
  }
  save(o: Order, ship = false) {
    if (ship && !confirm('Mark this order shipped and sell the reserved items?')) return;
    this.run(
      this.api.save(o.id, this.details, ship ? 'SHIPPED' : undefined),
      ship ? 'Shipment recorded' : 'Saved',
    );
  }
  toggle(id: number) {
    if (this.packed.has(id)) this.packed.delete(id);
    else this.packed.add(id);
  }
  print() {
    window.print();
  }
}
