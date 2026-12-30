import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { firstValueFrom } from 'rxjs';
import { environment } from '../enviroments';
import { routes } from '../app.routes';
import { authInterceptor } from './auth.interceptor';
import { AUTH_URL, AuthService } from './auth.service';

const USERS_URL = `${environment.apiUrl}/api/coin/users`;

function token(id: number, role: string, version = 1): string {
  return `header.${btoa(JSON.stringify({ sub: String(id), role, version }))}.signature`;
}

describe('Login', () => {
  let http: HttpTestingController;
  let client: HttpClient;
  let auth: AuthService;
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting(), provideRouter(routes)]
    });
    http = TestBed.inject(HttpTestingController);
    client = TestBed.inject(HttpClient);
    auth = TestBed.inject(AuthService);
    router = TestBed.inject(Router);
  });

  /** Auth requests wait for a browser lock, so they are sent a moment later. */
  async function nextRequest(url: string): Promise<TestRequest> {
    for (let attempt = 0; attempt < 100; attempt++) {
      const [request] = http.match(url);
      if (request) {
        return request;
      }
      await new Promise(resolve => setTimeout(resolve, 5));
    }
    throw new Error(`No request to ${url}`);
  }

  async function logIn(id = 7, role = 'USER'): Promise<void> {
    const done = firstValueFrom(auth.login('ana@example.com', 'password'));
    (await nextRequest(`${AUTH_URL}/login`)).flush({ accessToken: token(id, role) });
    await done;
  }

  function unauthorized(request: TestRequest): void {
    request.flush({ detail: 'Please log in again.' }, { status: 401, statusText: 'Unauthorized' });
  }

  describe('session', () => {
    it('should log in with the cookie enabled and without storing the token', async () => {
      const done = firstValueFrom(auth.login('ana@example.com', 'password'));
      const request = await nextRequest(`${AUTH_URL}/login`);
      expect(request.request.withCredentials).toBeTrue();
      request.flush({ accessToken: token(7, 'USER') });
      await done;

      expect(auth.user()).toEqual({ id: 7, isAdmin: false });
      expect(JSON.stringify({ ...localStorage, ...sessionStorage })).not.toContain(token(7, 'USER'));
    });

    it('should forget the user after logout', async () => {
      await logIn();
      const done = firstValueFrom(auth.logout());
      (await nextRequest(`${AUTH_URL}/logout`)).flush(null, { status: 204, statusText: 'No Content' });
      await done;

      expect(auth.user()).toBeNull();
    });

    it('should stay logged in when logout does not reach the server', async () => {
      await logIn();
      const done = firstValueFrom(auth.logout());
      (await nextRequest(`${AUTH_URL}/logout`)).error(new ProgressEvent('error'));

      await expectAsync(done).toBeRejected();
      expect(auth.user()).not.toBeNull();
    });
  });

  describe('interceptor', () => {
    it('should send the token only to the API', async () => {
      await logIn();
      client.get(USERS_URL).subscribe();
      client.get('https://other.example/data').subscribe();

      expect(http.expectOne(USERS_URL).request.headers.get('Authorization')).toBe(`Bearer ${token(7, 'USER')}`);
      expect(http.expectOne('https://other.example/data').request.headers.has('Authorization')).toBeFalse();
    });

    it('should share one refresh between parallel requests and repeat them', async () => {
      await logIn();
      const results = Promise.all([firstValueFrom(client.get(USERS_URL)), firstValueFrom(client.get(USERS_URL))]);
      http.match(USERS_URL).forEach(unauthorized);

      const newToken = token(7, 'USER', 2);
      const refresh = await nextRequest(`${AUTH_URL}/refresh`);
      expect(refresh.request.headers.has('Authorization')).toBeFalse();
      refresh.flush({ accessToken: newToken });
      await new Promise(resolve => setTimeout(resolve, 20));

      http.expectNone(`${AUTH_URL}/refresh`);
      const repeated = http.match(USERS_URL);
      expect(repeated.map(r => r.request.headers.get('Authorization'))).toEqual([`Bearer ${newToken}`, `Bearer ${newToken}`]);
      repeated.forEach(r => r.flush([]));
      expect(await results).toEqual([[], []]);
    });

    it('should not refresh again when the repeated request also fails', async () => {
      await logIn();
      const result = firstValueFrom(client.get(USERS_URL));
      unauthorized(http.expectOne(USERS_URL));
      (await nextRequest(`${AUTH_URL}/refresh`)).flush({ accessToken: token(7, 'USER', 2) });
      unauthorized(await nextRequest(USERS_URL));

      await expectAsync(result).toBeRejected();
      http.expectNone(`${AUTH_URL}/refresh`);
    });

    it('should open the login page when the session has ended', async () => {
      await logIn();
      const navigate = spyOn(router, 'navigate');
      const result = firstValueFrom(client.get(USERS_URL));
      unauthorized(http.expectOne(USERS_URL));
      unauthorized(await nextRequest(`${AUTH_URL}/refresh`));

      await expectAsync(result).toBeRejected();
      expect(auth.user()).toBeNull();
      expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { returnUrl: '/' } });
    });

    it('should keep the session when refreshing fails because of the connection', async () => {
      await logIn();
      const navigate = spyOn(router, 'navigate');
      const result = firstValueFrom(client.get(USERS_URL));
      unauthorized(http.expectOne(USERS_URL));
      (await nextRequest(`${AUTH_URL}/refresh`)).error(new ProgressEvent('error'));

      await expectAsync(result).toBeRejected();
      expect(auth.user()).not.toBeNull();
      expect(navigate).not.toHaveBeenCalled();
    });
  });

  describe('routes', () => {
    it('should ask for a login and remember the page', async () => {
      const harness = await RouterTestingHarness.create();
      const navigation = harness.navigateByUrl('/exchange-rates');
      unauthorized(await nextRequest(`${AUTH_URL}/refresh`));
      await navigation;

      expect(router.url).toBe('/login?returnUrl=%2Fexchange-rates');
    });

    it('should restore the session after a page reload', async () => {
      const harness = await RouterTestingHarness.create();
      const navigation = harness.navigateByUrl('/exchange-rates');
      (await nextRequest(`${AUTH_URL}/refresh`)).flush({ accessToken: token(7, 'USER') });
      await navigation;

      expect(router.url).toBe('/exchange-rates');
    });

    it('should send normal users to their own wallet', async () => {
      await logIn(7, 'USER');
      const harness = await RouterTestingHarness.create();

      for (const url of ['/', '/user-info/1', '/user-info/7']) {
        await harness.navigateByUrl(url);
        expect(router.url).toBe('/my-wallet');
      }
    });

    it('should let admins see the user list and any wallet', async () => {
      await logIn(1, 'ADMIN');
      const harness = await RouterTestingHarness.create();

      for (const url of ['/', '/user-info/7']) {
        await harness.navigateByUrl(url);
        expect(router.url).toBe(url);
      }
    });
  });

  describe('wallet page', () => {
    const API = `${environment.apiUrl}/api/coin`;
    const user = { id: 7, fullName: 'Ana Test', address: '', city: '', postal: '' };
    const details = { wallets: [], totalWorth: 0, lastPurchase: null };

    it('should load the own wallet without sending an ID', async () => {
      await logIn(7, 'USER');
      const harness = await RouterTestingHarness.create('/my-wallet');
      http.expectOne(`${API}/users/me`).flush(user);
      http.expectOne(`${API}/wallets/me/details`).flush(details);
      harness.detectChanges();

      expect(harness.routeNativeElement!.textContent).toContain('Ana Test');
    });

    it('should load the selected wallet for an admin', async () => {
      await logIn(1, 'ADMIN');
      const harness = await RouterTestingHarness.create('/user-info/7');
      http.expectOne(`${API}/users/7`).flush(user);
      http.expectOne(`${API}/wallets/details?idUser=7`).flush(details);
      harness.detectChanges();

      expect(harness.routeNativeElement!.textContent).toContain('Ana Test');
    });

    it('should show why loading failed', async () => {
      await logIn(7, 'USER');
      const harness = await RouterTestingHarness.create('/my-wallet');
      http.expectOne(`${API}/users/me`)
        .flush({ detail: 'Too many requests. Try again in 20 seconds.' }, { status: 429, statusText: 'Too Many Requests' });
      harness.detectChanges();

      expect(harness.routeNativeElement!.querySelector('[role=alert]')!.textContent).toContain('Try again in 20 seconds.');
      http.expectNone(`${AUTH_URL}/refresh`);
    });
  });

  describe('login page', () => {
    it('should show the reason and allow another attempt when login fails', async () => {
      const harness = await RouterTestingHarness.create('/login');
      const page = harness.routeNativeElement!;
      const type = (id: string, value: string) => {
        const input = page.querySelector<HTMLInputElement>(`#${id}`)!;
        input.value = value;
        input.dispatchEvent(new Event('input'));
      };
      type('email', 'ana@example.com');
      type('password', 'wrong');
      page.querySelector<HTMLButtonElement>('button')!.click();
      (await nextRequest(`${AUTH_URL}/login`))
        .flush({ detail: 'Invalid email or password.' }, { status: 401, statusText: 'Unauthorized' });
      await new Promise(resolve => setTimeout(resolve, 20));
      harness.detectChanges();

      expect(page.querySelector('[role=alert]')!.textContent).toBe('Invalid email or password.');
      expect(page.querySelector<HTMLButtonElement>('button')!.disabled).toBeFalse();
      http.expectNone(`${AUTH_URL}/refresh`);
    });
  });
});
