import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { signal } from '@angular/core';
import { sessionExpiredInterceptor } from './session-expired.interceptor';
import { AuthService } from '../services/auth';

describe('sessionExpiredInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let router: jasmine.SpyObj<Router>;
  let authService: { isAuthenticated: ReturnType<typeof signal<boolean>>; expireSession: jasmine.Spy };

  beforeEach(() => {
    router = jasmine.createSpyObj<Router>('Router', ['navigate'], { url: '/modules/3' });
    authService = { isAuthenticated: signal(true), expireSession: jasmine.createSpy('expireSession') };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([sessionExpiredInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: router },
        { provide: AuthService, useValue: authService },
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('expires the session and redirects to /login on 401', () => {
    let failed = false;
    http.get('/api/modules').subscribe({ error: () => (failed = true) });
    httpMock.expectOne('/api/modules').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(failed).toBeTrue();
    expect(authService.expireSession).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/login'], { queryParams: { returnUrl: '/modules/3' } });
  });

  it('ignores 401 from /auth endpoints', () => {
    http.post('/api/auth/login', {}).subscribe({ error: () => {} });
    httpMock.expectOne('/api/auth/login').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(authService.expireSession).not.toHaveBeenCalled();
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('ignores other errors such as 403', () => {
    http.get('/api/users').subscribe({ error: () => {} });
    httpMock.expectOne('/api/users').flush(null, { status: 403, statusText: 'Forbidden' });

    expect(authService.expireSession).not.toHaveBeenCalled();
  });

  it('does nothing when the user is already logged out', () => {
    authService.isAuthenticated.set(false);
    http.get('/api/modules').subscribe({ error: () => {} });
    httpMock.expectOne('/api/modules').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(router.navigate).not.toHaveBeenCalled();
  });
});
