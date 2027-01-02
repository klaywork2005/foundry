import { Routes } from '@angular/router';

import { authGuard } from './core/guards/auth.guard';
import { Dashboard } from './features/dashboard/dashboard';
import { Login } from './features/login/login';
import { Products } from './features/products/products';
import { OrderList } from './features/orders/order-list/order-list';
import { OrderDetail } from './features/orders/order-detail/order-detail';
import { NewOrder } from './features/orders/new-order/new-order';
import { Inventory } from './features/inventory';
import { Reports } from './features/reports';
import { Preferences } from './features/preferences';

export const routes: Routes = [
  { path: 'login', component: Login },
  { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
  { path: 'dashboard', component: Dashboard, canActivate: [authGuard] },
  { path: 'products', component: Products, canActivate: [authGuard] },
  { path: 'inventory', component: Inventory, data: { inventory: true }, canActivate: [authGuard] },
  {
    path: 'production',
    component: Inventory,
    data: { production: true },
    canActivate: [authGuard],
  },
  { path: 'sales', component: Reports, data: { sales: true }, canActivate: [authGuard] },
  { path: 'stats', component: Reports, data: { stats: true }, canActivate: [authGuard] },
  {
    path: 'connections',
    component: Preferences,
    data: { connections: true },
    canActivate: [authGuard],
  },
  { path: 'settings', component: Preferences, data: { settings: true }, canActivate: [authGuard] },
  { path: 'orders', component: OrderList, canActivate: [authGuard] },
  { path: 'orders/new', component: NewOrder, canActivate: [authGuard] },
  {
    path: 'orders/:id/packing-slip',
    component: OrderDetail,
    data: { mode: 'packing-slip' },
    canActivate: [authGuard],
  },
  {
    path: 'orders/:id/print-plan',
    component: OrderDetail,
    data: { mode: 'print-plan' },
    canActivate: [authGuard],
  },
  {
    path: 'orders/:id/shipment',
    component: OrderDetail,
    data: { mode: 'shipment' },
    canActivate: [authGuard],
  },
  { path: 'orders/:id', component: OrderDetail, canActivate: [authGuard] },
  { path: '**', redirectTo: 'dashboard' },
];
