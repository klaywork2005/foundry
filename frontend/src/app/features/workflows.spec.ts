import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Inventory } from './inventory';
import { NewOrder } from './orders/new-order/new-order';
import { Reports } from './reports';
import { Preferences } from './preferences';

describe('Shop workflows', () => {
  let http: HttpTestingController;
  const unit = {
    id: 1,
    itemCode: 'PL-01',
    designName: 'Planter',
    sizeInches: 10,
    finishCode: 'WHT',
    finishName: 'White',
    listPrice: 50,
    productionCost: 15,
    status: 'AVAILABLE',
  };
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('loads variants for a selected design and submits a real inventory request', async () => {
    const fixture = TestBed.createComponent(Inventory);
    fixture.detectChanges();
    http.expectOne('/api/designs').flush([{ id: 3, name: 'Planter' }]);
    http.expectOne('/api/items').flush([]);
    await fixture.whenStable();
    const page: HTMLElement = fixture.nativeElement;
    const select = page.querySelector('select')!;
    select.selectedIndex = 1;
    select.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    http
      .expectOne('/api/designs/3/variants')
      .flush([{ sizeInches: 10, finishCode: 'WHT', finishName: 'White', price: 50 }]);
    await fixture.whenStable();
    const variant = page.querySelectorAll('select')[1];
    variant.selectedIndex = 0;
    variant.dispatchEvent(new Event('change'));
    const code = page.querySelector<HTMLInputElement>('input[name=code]')!;
    code.value = 'PL-01';
    code.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    const button = page.querySelector<HTMLButtonElement>('button.primary')!;
    expect(button.disabled).toBe(false);
    button.click();
    const create = http.expectOne('/api/items');
    expect(create.request.body).toMatchObject({
      designId: 3,
      sizeInches: 10,
      finishCode: 'WHT',
      itemCode: 'PL-01',
    });
    create.flush({ ...unit, status: 'PRINTING' });
    await fixture.whenStable();
    expect(page.textContent).toContain('Move to CLEANUP');
  });
  it('reserves the selected unit and shows its price', async () => {
    const fixture = TestBed.createComponent(NewOrder);
    fixture.detectChanges();
    http.expectOne('/api/items?status=AVAILABLE').flush([unit]);
    await fixture.whenStable();
    const page: HTMLElement = fixture.nativeElement;
    const ref = page.querySelector<HTMLInputElement>('input[name=reference]')!;
    ref.value = 'ABC';
    ref.dispatchEvent(new Event('input'));
    page.querySelector<HTMLInputElement>('input[type=checkbox]')!.click();
    await fixture.whenStable();
    expect(page.textContent).toContain('$50.00');
    page.querySelector<HTMLButtonElement>('button.primary')!.click();
    const create = http.expectOne('/api/orders');
    expect(create.request.body.physicalItemIds).toEqual([1]);
    create.flush({ message: 'Order already exists' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    expect(page.textContent).toContain('Order already exists');
  });
  it('excludes cancelled sales and counts a resold unit once', async () => {
    const fixture = TestBed.createComponent(Reports);
    fixture.detectChanges();
    const sale = {
      orderNumber: 'S1',
      channel: 'DIRECT',
      status: 'SHIPPED',
      totalAmount: 50,
      items: [{ physicalItemId: 1 }],
    };
    http.expectOne('/api/orders').flush([
      { ...sale, id: 1, status: 'CANCELLED' },
      { ...sale, id: 2 },
    ]);
    http.expectOne('/api/items').flush([unit]);
    await fixture.whenStable();
    expect(fixture.componentInstance.profit).toBe(35);
    expect(fixture.componentInstance.revenue).toBe(50);
    fixture.componentInstance.channel = 'Other';
    expect(fixture.componentInstance.revenue).toBe(0);
  });
  it('refuses imports with repeated item codes before creating an order', async () => {
    const component = TestBed.createComponent(Preferences).componentInstance;
    const file = {
      size: 128,
      text: async () =>
        JSON.stringify({ orderNumber: 'WEB1', channel: 'Web', itemCodes: ['PL-01', 'PL-01'] }),
    };
    await component.read({ target: { files: [file] } } as unknown as Event);
    http.expectOne('/api/items?status=AVAILABLE').flush([unit]);
    expect(component.draft()).toBeNull();
    expect(component.message()).toContain('different available unit');
  });
});
