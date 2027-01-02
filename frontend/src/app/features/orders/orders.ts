import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

export interface Details {
  customer?: string;
  email?: string;
  address?: string;
  shipBy?: string;
  payment?: string;
  note?: string;
  plan?: string;
  printer?: string;
  material?: string;
  trays?: number;
  grams?: number;
  inspected?: boolean;
  carrier?: string;
  service?: string;
  tracking?: string;
  packaging?: string;
  shipDate?: string;
}
export interface OrderInput {
  orderNumber: string;
  channel: string;
  physicalItemIds: number[];
  details: Details;
}
export interface Order {
  id: number;
  orderNumber: string;
  channel: string;
  status: string;
  totalAmount: number;
  orderedAt: string;
  details: Details | null;
  history: string | null;
  items: {
    physicalItemId: number;
    itemCode: string;
    designName: string;
    sizeInches: number;
    finishName: string;
    unitPrice: number;
  }[];
}
export const statuses = ['NEW', 'IN_PROGRESS', 'READY_TO_SHIP', 'SHIPPED', 'CANCELLED'];

@Injectable({ providedIn: 'root' })
export class OrdersApi {
  private http = inject(HttpClient);
  private url = '/api/orders';
  list() {
    return this.http.get<Order[]>(this.url);
  }
  get(id: number) {
    return this.http.get<Order>(this.url + '/' + id);
  }
  create(input: OrderInput) {
    return this.http.post<Order>(this.url, input);
  }
  save(id: number, details: Details, nextStatus?: string) {
    return this.http.patch<Order>(
      this.url + '/' + id + '/details',
      { ...details, shipDate: details.shipDate || null, shipBy: details.shipBy || null },
      { params: nextStatus ? { nextStatus } : undefined },
    );
  }
}
