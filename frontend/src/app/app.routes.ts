import { Routes } from '@angular/router';

import { Dashboard } from './features/dashboard/dashboard';
import { Products } from './features/products/products';
import { OrderList } from './features/orders/order-list/order-list';
import { OrderDetail } from './features/orders/order-detail/order-detail';
import { NewOrder } from './features/orders/new-order/new-order';
import { PackingSlip } from './features/orders/packing-slip/packing-slip';
import { PrintPlan } from './features/orders/print-plan/print-plan';
import { Shipment } from './features/orders/shipment/shipment';

export const routes: Routes = [
  { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
  { path: 'dashboard', component: Dashboard },
  { path: 'products', component: Products },
  { path: 'orders', component: OrderList },
  { path: 'orders/new', component: NewOrder },
  { path: 'orders/:id/packing-slip', component: PackingSlip },
  { path: 'orders/:id/print-plan', component: PrintPlan },
  { path: 'orders/:id/shipment', component: Shipment },
  { path: 'orders/:id', component: OrderDetail },
  { path: '**', redirectTo: 'dashboard' },
];
