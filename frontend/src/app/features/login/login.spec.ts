import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Login } from './login';

describe('Login', () => {
  let fixture: ComponentFixture<Login>;
  let httpMock: HttpTestingController;
  let router: Router;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Login],
      providers: [
        provideRouter([{ path: 'products', component: Login }]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Login);
    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    fixture.detectChanges();
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('does not call login API when form is empty', () => {
    const form = (fixture.nativeElement as HTMLElement).querySelector('form')!;
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    httpMock.expectNone('/api/auth/csrf');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Username is required.');
  });

  it('redirects to /products on successful sign in', async () => {
    const root = fixture.nativeElement as HTMLElement;
    const inputs = root.querySelectorAll('input');
    inputs[0].value = 'admin';
    inputs[0].dispatchEvent(new Event('input'));
    inputs[1].value = 'secret';
    inputs[1].dispatchEvent(new Event('input'));
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    httpMock.expectOne('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', token: 't1' });
    httpMock.expectOne('/api/auth/login').flush({ username: 'admin', roles: ['ROLE_OWNER'] });
    await fixture.whenStable();

    expect(router.url).toBe('/products');
  });

  it('displays backend error message when login fails', async () => {
    const root = fixture.nativeElement as HTMLElement;
    const inputs = root.querySelectorAll('input');
    inputs[0].value = 'admin';
    inputs[0].dispatchEvent(new Event('input'));
    inputs[1].value = 'wrong';
    inputs[1].dispatchEvent(new Event('input'));
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    httpMock.expectOne('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', token: 't1' });
    httpMock
      .expectOne('/api/auth/login')
      .flush({ status: 401, message: 'Invalid credentials' }, { status: 401, statusText: 'Unauthorized' });

    fixture.detectChanges();
    await fixture.whenStable();

    expect(root.textContent).toContain('Invalid credentials');
  });
});
