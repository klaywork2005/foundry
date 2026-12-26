import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { CatalogApiService } from './catalog-api.service';

describe('CatalogApiService', () => {
  let service: CatalogApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(CatalogApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('fetches product designs from /api/designs', () => {
    let resultLength = 0;
    service.listDesigns().subscribe((designs) => (resultLength = designs.length));

    const req = httpMock.expectOne('/api/designs');
    expect(req.request.method).toBe('GET');
    req.flush([{ id: 1, skuPrefix: 'DRG', name: 'Articulated Dragon', description: null, active: true }]);

    expect(resultLength).toBe(1);
  });

  it('posts a new design to /api/designs', () => {
    const payload = { skuPrefix: 'DRG', name: 'Articulated Dragon', description: 'Flexi' };
    let createdSku = '';

    service.createDesign(payload).subscribe((design) => (createdSku = design.skuPrefix));

    const req = httpMock.expectOne('/api/designs');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(payload);
    req.flush({ id: 1, ...payload, active: true });

    expect(createdSku).toBe('DRG');
  });

  it('fetches variants for a design', () => {
    let variantPrice = 0;
    service.getVariants(1).subscribe((variants) => (variantPrice = variants[0].price));

    const req = httpMock.expectOne('/api/designs/1/variants');
    expect(req.request.method).toBe('GET');
    req.flush([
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

    expect(variantPrice).toBe(60);
  });
});
