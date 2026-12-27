import { Routes } from '@angular/router';

import { authGuard } from './core/guards/auth.guard';
import { Dashboard } from './features/dashboard/dashboard';
import { Login } from './features/login/login';
import { Products } from './features/products/products';
import { OrderList } from './features/orders/order-list/order-list';
import { OrderDetail } from './features/orders/order-detail/order-detail';
import { NewOrder } from './features/orders/new-order/new-order';
import { PackingSlip } from './features/orders/packing-slip/packing-slip';
import { PrintPlan } from './features/orders/print-plan/print-plan';
import { Shipment } from './features/orders/shipment/shipment';

export const routes: Routes = [
  { path: 'login', component: Login },
  { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
  { path: 'dashboard', component: Dashboard, canActivate: [authGuard] },
  { path: 'products', component: Products, canActivate: [authGuard] },
  { path: 'orders', component: OrderList, canActivate: [authGuard] },
  { path: 'orders/new', component: NewOrder, canActivate: [authGuard] },
  { path: 'orders/:id/packing-slip', component: PackingSlip, canActivate: [authGuard] },
  { path: 'orders/:id/print-plan', component: PrintPlan, canActivate: [authGuard] },
  { path: 'orders/:id/shipment', component: Shipment, canActivate: [authGuard] },
  { path: 'orders/:id', component: OrderDetail, canActivate: [authGuard] },
  { path: '**', redirectTo: 'dashboard' },
];
