import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, signal } from '@angular/core';
import { Observable, catchError, defer, finalize, firstValueFrom, from, map, of, shareReplay } from 'rxjs';
import { environment } from '../enviroments';

export const AUTH_URL = `${environment.apiUrl}/api/coin/auth`;

export interface CurrentUser {
  id: number;
  isAdmin: boolean;
}

interface TokenResponse {
  accessToken: string;
}

/**
 * Keeps the access token in memory only. The refresh token is in an HttpOnly cookie that this code
 * can't read, so after a page reload the session is restored by asking the server for a new token.
 */
@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private readonly token = signal<string | null>(null);
  private refreshing?: Observable<void>;

  /** For deciding what to show. The server decides what is allowed. */
  readonly user = computed(() => readUser(this.token()));

  constructor(private http: HttpClient) { }

  get accessToken(): string | null {
    return this.token();
  }

  login(email: string, password: string): Observable<void> {
    return this.requestToken('login', { email, password });
  }

  register(fullName: string, email: string, password: string): Observable<void> {
    return this.requestToken('register', { fullName, email, password });
  }

  /** Requests that need a new token at the same time share one refresh. */
  refresh(): Observable<void> {
    this.refreshing ??= this.requestToken('refresh', {}).pipe(
      finalize(() => this.refreshing = undefined),
      shareReplay(1)
    );
    return this.refreshing;
  }

  /** Emits whether somebody is logged in, restoring the session first if needed. */
  restoreSession(): Observable<boolean> {
    if (this.token()) {
      return of(true);
    }
    return this.refresh().pipe(map(() => true), catchError(() => of(false)));
  }

  logout(): Observable<void> {
    return this.inTurn(async () => {
      await firstValueFrom(this.http.post(`${AUTH_URL}/logout`, {}, { withCredentials: true }));
      this.token.set(null);
    });
  }

  private requestToken(path: string, body: object): Observable<void> {
    return this.inTurn(async () => {
      try {
        const response = await firstValueFrom(
          this.http.post<TokenResponse>(`${AUTH_URL}/${path}`, body, { withCredentials: true }));
        this.token.set(response.accessToken);
      } catch (error) {
        // Keep the session when only the connection failed.
        if (path === 'refresh' && error instanceof HttpErrorResponse && error.status === 401) {
          this.token.set(null);
        }
        throw error;
      }
    });
  }

  /**
   * Runs requests that change the cookie one at a time across all browser tabs. Two tabs sending the
   * same refresh token would look like theft to the server, which would then end the session.
   */
  private inTurn(action: () => Promise<void>): Observable<void> {
    // Browsers offer locks only on HTTPS and localhost.
    return defer(() => from(navigator.locks ? navigator.locks.request('testcoin-auth', action) : action()));
  }
}

function readUser(token: string | null): CurrentUser | null {
  if (!token) {
    return null;
  }
  const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
  const claims = JSON.parse(atob(payload));
  return { id: Number(claims.sub), isAdmin: claims.role === 'ADMIN' };
}
