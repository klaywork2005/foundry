import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Products } from './products';

describe('Products', () => {
  let fixture: ComponentFixture<Products>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Products],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(Products);
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('renders loaded designs, variants, and physical items', async () => {
    httpMock.expectOne('/api/designs').flush([
      { id: 1, skuPrefix: 'DRG', name: 'Articulated Dragon', description: null, active: true },
    ]);
    httpMock.expectOne('/api/items').flush([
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
    httpMock.expectOne('/api/designs/1/variants').flush([
      {
        designId: 1,
        designName: 'Articulated Dragon',
        sizeInches: 10,
        finishCode: 'BRZ',
        finishName: 'Handpainted Bronze',
        handpainted: true,
        price: 60,
      },
    ]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Articulated Dragon');
    expect(text).toContain('DRG-10-BRZ-0001');
    expect(text).toContain('$60.00');
  });

  it('shows an empty message when no designs exist', async () => {
    httpMock.expectOne('/api/designs').flush([]);
    httpMock.expectOne('/api/items').flush([]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('No product designs yet');
    expect(text).toContain('No physical items recorded yet');
  });

  it('displays API error message when loading fails', async () => {
    httpMock
      .expectOne('/api/designs')
      .flush(
        {
          status: 500,
          error: 'Internal Server Error',
          message: 'Database temporarily unavailable',
          fieldErrors: {},
          timestamp: '2026-12-26T20:00:00Z',
        },
        { status: 500, statusText: 'Internal Server Error' },
      );
    httpMock.expectOne('/api/items').flush([]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Database temporarily unavailable');
  });
});
