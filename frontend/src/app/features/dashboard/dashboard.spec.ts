import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Dashboard } from './dashboard';

describe('Dashboard', () => {
  let component: Dashboard;
  let fixture: ComponentFixture<Dashboard>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
      imports: [Dashboard],
    }).compileComponents();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should create', () => {
    httpMock.expectOne('/api/dashboard/summary').flush({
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
    });
    expect(component).toBeTruthy();
  });

  it('should display live revenue, profit, and recent orders', async () => {
    httpMock.expectOne('/api/dashboard/summary').flush({
      totalOrders: 4,
      openOrders: 2,
      totalItems: 10,
      inProductionItems: 3,
      availableItems: 5,
      soldItems: 2,
      totalRevenue: 180,
      totalProductionCost: 54.75,
      grossProfit: 125.25,
      recentOrders: [{ id: 1, orderNumber: 'ORD-1048', status: 'NEW', totalAmount: 60 }],
    });

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Dashboard');
    expect(text).toContain('$180.00');
    expect(text).toContain('$125.25');
    expect(text).toContain('ORD-1048');
  });
});
