import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { InventoryApiService } from './inventory-api.service';

describe('InventoryApiService', () => {
  let service: InventoryApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(InventoryApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('filters physical items by status query param', () => {
    let count = 0;
    service.listItems('AVAILABLE').subscribe((items) => (count = items.length));

    const req = httpMock.expectOne('/api/items?status=AVAILABLE');
    expect(req.request.method).toBe('GET');
    req.flush([
      {
        id: 1,
        designId: 1,
        designName: 'Articulated Dragon',
        sizeInches: 10,
        finishCode: 'BRZ',
        finishName: 'Handpainted Bronze',
        handpainted: true,
        itemCode: 'DRG-10-BRZ-0001',
        status: 'AVAILABLE',
        productionCost: 19.95,
        listPrice: 60,
      },
    ]);

    expect(count).toBe(1);
  });

  it('posts a new physical item to /api/items', () => {
    const payload = {
      designId: 1,
      sizeInches: 10,
      finishCode: 'BRZ',
      itemCode: 'DRG-10-BRZ-0001',
      productionCost: 19.95,
    };
    let createdCode = '';

    service.createItem(payload).subscribe((item) => (createdCode = item.itemCode));

    const req = httpMock.expectOne('/api/items');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(payload);
    req.flush({
      id: 1,
      designName: 'Articulated Dragon',
      finishName: 'Handpainted Bronze',
      handpainted: true,
      status: 'PRINTING',
      listPrice: 60,
      ...payload,
    });

    expect(createdCode).toBe('DRG-10-BRZ-0001');
  });
});
