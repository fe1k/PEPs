import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AuthService } from './auth';
import { environment } from '../../environments/environment';
import { AuthResponse } from '../models/interfaces';

const BASE_URL = (environment as any).apiUrl || 'http://localhost:8080/PEPs_back';

/** Lets the async verifySession() settle after the /auth/me response is flushed. */
const nextTick = () => new Promise(resolve => setTimeout(resolve));

function authResponse(role: string, overrides: Partial<AuthResponse> = {}): AuthResponse {
  return {
    authenticated: true,
    userId: 1,
    login: 'tester',
    role,
    supervisedSpecies: [{ speciesId: 1, name: 'Macaws', description: null }],
    message: 'Authentication successful.',
    ...overrides,
  };
}

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;

  function createService(meResponse: AuthResponse | null) {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
    const meReq = httpMock.expectOne(`${BASE_URL}/auth/me`);
    if (meResponse) {
      meReq.flush(meResponse);
    } else {
      meReq.flush(null, { status: 401, statusText: 'Unauthorized' });
    }
  }

  async function loginAs(role: string) {
    const promise = service.login('tester', 'secret');
    httpMock.expectOne(`${BASE_URL}/auth/login`).flush(authResponse(role));
    return promise;
  }

  beforeEach(() => sessionStorage.clear());
  afterEach(() => httpMock.verify());

  it('should start unauthenticated when /auth/me answers 401', async () => {
    createService(null);
    await nextTick();
    expect(service.isAuthenticated()).toBeFalse();
    expect(service.isInitialized()).toBeTrue();
  });

  it('should restore the session from /auth/me', async () => {
    createService(authResponse('ROLE_CHERCHEUR'));
    await nextTick();
    expect(service.isAuthenticated()).toBeTrue();
    expect(service.currentRole()).toBe('ROLE_CHERCHEUR');
    expect(service.supervisedSpecies().length).toBe(1);
  });

  it('should store user, role and species on successful login', async () => {
    createService(null);
    const result = await loginAs('ROLE_SOIGNEUR');
    expect(result.success).toBeTrue();
    expect(service.currentUserId()).toBe(1);
    expect(service.currentRole()).toBe('ROLE_SOIGNEUR');
    expect(service.supervisedSpecies()[0].name).toBe('Macaws');
    expect(JSON.parse(sessionStorage.getItem('peps_auth_session')!).role).toBe('ROLE_SOIGNEUR');
  });

  it('should report an error on failed login', async () => {
    createService(null);
    const promise = service.login('tester', 'wrong');
    httpMock.expectOne(`${BASE_URL}/auth/login`).flush(null, { status: 401, statusText: 'Unauthorized' });
    const result = await promise;
    expect(result.success).toBeFalse();
    expect(service.isAuthenticated()).toBeFalse();
  });

  it('should refuse empty credentials without calling the backend', async () => {
    createService(null);
    const result = await service.login('', '');
    expect(result.success).toBeFalse();
  });

  it('should clear state on logout', async () => {
    createService(null);
    await loginAs('ROLE_ADMIN');
    service.logout();
    httpMock.expectOne(`${BASE_URL}/auth/logout`).flush({});
    expect(service.isAuthenticated()).toBeFalse();
    expect(service.supervisedSpecies()).toEqual([]);
    expect(sessionStorage.getItem('peps_auth_session')).toBeNull();
  });

  it('ROLE_ADMIN is admin and can edit', async () => {
    createService(null);
    await loginAs('ROLE_ADMIN');
    expect(service.isAdmin()).toBeTrue();
    expect(service.canEdit()).toBeTrue();
  });

  it('ROLE_SOIGNEUR can edit but is not admin', async () => {
    createService(null);
    await loginAs('ROLE_SOIGNEUR');
    expect(service.isAdmin()).toBeFalse();
    expect(service.canEdit()).toBeTrue();
  });

  it('ROLE_CHERCHEUR is read-only', async () => {
    createService(null);
    await loginAs('ROLE_CHERCHEUR');
    expect(service.isAdmin()).toBeFalse();
    expect(service.canEdit()).toBeFalse();
  });
});
