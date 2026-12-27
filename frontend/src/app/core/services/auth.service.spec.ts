import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('fetches CSRF token before posting login credentials', () => {
    let loggedInUser = '';
    service.login({ username: 'admin', password: 'secret' }).subscribe((user) => {
      loggedInUser = user.username;
    });

    const csrfReq = httpMock.expectOne('/api/auth/csrf');
    expect(csrfReq.request.method).toBe('GET');
    csrfReq.flush({ headerName: 'X-XSRF-TOKEN', token: 'abc' });

    const loginReq = httpMock.expectOne('/api/auth/login');
    expect(loginReq.request.method).toBe('POST');
    expect(loginReq.request.body).toEqual({ username: 'admin', password: 'secret' });
    loginReq.flush({ username: 'admin', roles: ['ROLE_OWNER'] });

    expect(loggedInUser).toBe('admin');
    expect(service.user()?.username).toBe('admin');
  });

  it('returns true when /api/auth/me succeeds', () => {
    let result = false;
    service.checkSession().subscribe((ok) => (result = ok));

    const req = httpMock.expectOne('/api/auth/me');
    req.flush({ username: 'admin', roles: ['ROLE_OWNER'] });

    expect(result).toBe(true);
    expect(service.user()?.roles).toEqual(['ROLE_OWNER']);
  });

  it('returns false when /api/auth/me returns 401', () => {
    let result = true;
    service.checkSession().subscribe((ok) => (result = ok));

    const req = httpMock.expectOne('/api/auth/me');
    req.flush({ status: 401, message: 'Authentication required' }, { status: 401, statusText: 'Unauthorized' });

    expect(result).toBe(false);
    expect(service.user()).toBeNull();
  });

  it('clears user on logout', () => {
    service.user.set({ username: 'admin', roles: ['ROLE_OWNER'] });
    service.logout().subscribe();

    const req = httpMock.expectOne('/api/auth/logout');
    expect(req.request.method).toBe('POST');
    req.flush(null, { status: 204, statusText: 'No Content' });

    expect(service.user()).toBeNull();
  });
});
