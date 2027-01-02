import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from './core/services/auth.service';
import { DashboardApiService } from './core/services/dashboard-api.service';
import { OrdersApi } from './features/orders/orders';
import { InventoryApiService } from './core/services/inventory-api.service';
import { throwError } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';

const orders = ['1048', '1050'].map((id) => ({
  id,
  orderNumber: id,
  customer: 'Customer ' + id,
  details: { customer: 'Customer ' + id },
  items: [],
  status: 'NEW',
  totalAmount: 0,
  channel: 'Direct',
}));
import { routes } from './app.routes';
import { App } from './app';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter(routes),
        provideHttpClient(),
        { provide: InventoryApiService, useValue: { listItems: () => of([]) } },
        {
          provide: OrdersApi,
          useValue: {
            list: () => of([...orders]),
            get: (id: number) => {
              const order = orders.find((o) => o.id === String(id));
              return order
                ? of(order)
                : throwError(
                    () =>
                      new HttpErrorResponse({ status: 404, error: { message: 'Order not found' } }),
                  );
            },
          },
        },
        {
          provide: AuthService,
          useValue: {
            checkSession: () => of(true),
            logout: () => of(undefined),
          },
        },
        {
          provide: DashboardApiService,
          useValue: {
            getSummary: () =>
              of({
                totalOrders: 0,
                openOrders: 0,
                totalItems: 0,
                inProductionItems: 0,
                availableItems: 0,
                soldItems: 0,
                totalRevenue: 0,
                totalProductionCost: 0,
                grossProfit: 0,
                recentOrders: [],
              }),
          },
        },
      ],
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('redirects to Dashboard and switches pages using the sidebar links', async () => {
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    const root = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await router.navigateByUrl('/');
    await fixture.whenStable();

    const dashboard = root.querySelector<HTMLAnchorElement>('nav a[href="/dashboard"]')!;
    const orders = root.querySelector<HTMLAnchorElement>('nav a[href="/orders"]')!;
    expect(orders.textContent?.trim()).toBe('Orders');
    expect(router.url).toBe('/dashboard');
    expect(dashboard.getAttribute('aria-current')).toBe('page');
    expect(root.querySelector('h1')?.textContent).toBe('Dashboard');

    orders.click();
    await fixture.whenStable();
    expect(router.url).toBe('/orders');
    expect(root.querySelector('h1')?.textContent).toBe('Orders');
    expect(root.querySelector('nav a.active')).toBe(orders);
    expect(orders.getAttribute('aria-current')).toBe('page');
    expect(dashboard.hasAttribute('aria-current')).toBe(false);

    dashboard.click();
    await fixture.whenStable();
    expect(router.url).toBe('/dashboard');
    expect(root.querySelector('nav a.active')).toBe(dashboard);
    expect(root.querySelector('h1')?.textContent).toBe('Dashboard');
  });

  it('opens new orders, details, and fulfillment pages from links', async () => {
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    const root = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await router.navigateByUrl('/dashboard');
    await fixture.whenStable();
    async function follow(url: string, title: string) {
      const link = root.querySelector<HTMLAnchorElement>('.page-content a[href="' + url + '"]');
      expect(link).toBeTruthy();
      link!.click();
      await fixture.whenStable();
      expect(router.url).toBe(url);
      expect(root.querySelector('h1')?.textContent?.trim()).toBe(title);
      expect(root.querySelector('nav a.active')?.textContent?.trim()).toBe('Orders');
    }
    await follow('/orders', 'Orders');
    await follow('/orders/new', 'New order');
    await follow('/orders', 'Orders');
    await follow('/orders/1048', 'Order #1048');
    await follow('/orders/1048/print-plan', 'Print plan #1048');
    await follow('/orders/1048', 'Order #1048');
    await follow('/orders/1048/shipment', 'Shipment #1048');
    await follow('/orders/1048/packing-slip', 'Foundry · Packing slip #1048');
    await follow('/orders/1048', 'Order #1048');
    await follow('/orders', 'Orders');
  });

  it('updates the customer on ID changes and handles unknown URLs', async () => {
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    const root = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    const firstCustomer = orders.find((order) => order.id === '1048')!.customer;
    const nextCustomer = orders.find((order) => order.id === '1050')!.customer;
    expect(firstCustomer).not.toBe(nextCustomer);
    for (const [url, text] of [
      ['/orders/1048/shipment', firstCustomer],
      ['/orders/1048/packing-slip', firstCustomer],
      ['/orders/1048', firstCustomer],
      ['/orders/1050', nextCustomer],
      ['/orders/1050/shipment', nextCustomer],
      ['/orders/1050/packing-slip', nextCustomer],
      ['/orders/9999', 'Order not found'],
      ['/missing', 'Dashboard'],
    ]) {
      await router.navigateByUrl(url);
      await fixture.whenStable();
      expect(root.querySelector('main')?.textContent).toContain(text);
    }
    expect(router.url).toBe('/dashboard');
  });
});
