import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { catchError, map, Observable, of, switchMap, tap } from 'rxjs';
import { AuthUser, LoginRequest } from '../models/foundry-api';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private sessionChecked = false;

  readonly user = signal<AuthUser | null>(null);

  ensureCsrfToken(): Observable<unknown> {
    return this.http.get('/api/auth/csrf');
  }

  checkSession(): Observable<boolean> {
    if (this.user() !== null) {
      return of(true);
    }
    if (this.sessionChecked) {
      return of(false);
    }
    return this.http.get<AuthUser>('/api/auth/me').pipe(
      tap((user) => {
        this.user.set(user);
        this.sessionChecked = true;
      }),
      map(() => true),
      catchError(() => {
        this.user.set(null);
        this.sessionChecked = true;
        return of(false);
      }),
    );
  }

  login(request: LoginRequest): Observable<AuthUser> {
    return this.ensureCsrfToken().pipe(
      switchMap(() => this.http.post<AuthUser>('/api/auth/login', request)),
      tap((user) => {
        this.user.set(user);
        this.sessionChecked = true;
      }),
    );
  }

  logout(): Observable<void> {
    sessionStorage.removeItem('foundry-draft:'+location.port);
    return this.http.post<void>('/api/auth/logout', {}).pipe(
      tap(() => {
        this.user.set(null);
        this.sessionChecked = true;
      }),
    );
  }
}
