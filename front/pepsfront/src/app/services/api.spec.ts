import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { ApiService } from './api';
import { environment } from '../../environments/environment';

describe('ApiService', () => {
  let service: ApiService;
  let httpMock: HttpTestingController;
  const BASE_URL = (environment as any).apiUrl || 'http://localhost:8080/PEPs_back';

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  describe('Dashboard', () => {
    it('should call /dashboard without params when no filter is given', () => {
      service.getDashboardStats().subscribe();
      const req = httpMock.expectOne(r => r.url === `${BASE_URL}/dashboard`);
      expect(req.request.params.keys()).toEqual([]);
      expect(req.request.withCredentials).toBeTrue();
      req.flush({ totalInteractions: 0, activeModules: 0, lastInteraction: '' });
    });

    it('should send speciesId and ISO date range', () => {
      service.getDashboardStats(3, '2026-11-01T00:00:00', '2026-11-30T23:59:59').subscribe();
      const req = httpMock.expectOne(r => r.url === `${BASE_URL}/dashboard`);
      expect(req.request.params.get('speciesId')).toBe('3');
      expect(req.request.params.get('startDate')).toBe('2026-11-01T00:00:00');
      expect(req.request.params.get('endDate')).toBe('2026-11-30T23:59:59');
      req.flush({});
    });

    it('should call /daily-stats with speciesId', () => {
      service.getDailyStats(1).subscribe();
      const req = httpMock.expectOne(r => r.url === `${BASE_URL}/daily-stats`);
      expect(req.request.params.get('speciesId')).toBe('1');
      expect(req.request.params.has('role')).toBeFalse();
      req.flush([]);
    });
  });

  describe('Interactions', () => {
    it('should request a page of interactions', () => {
      service.getInteractions(2, 50).subscribe(page => expect(page.totalElements).toBe(1));
      const req = httpMock.expectOne(r => r.url === `${BASE_URL}/interactions`);
      expect(req.request.params.get('page')).toBe('2');
      expect(req.request.params.get('size')).toBe('50');
      req.flush({ content: [{ interactionId: 1 }], totalElements: 1, totalPages: 1, number: 2, size: 50 });
    });

    it('should fetch every page of interactions', () => {
      let result: any[] = [];
      service.getAllInteractions(2).subscribe(list => (result = list));
      const page = (n: number, ids: number[]) =>
        ({ content: ids.map(interactionId => ({ interactionId })), totalElements: 5, totalPages: 3, number: n, size: 2 });

      httpMock.expectOne(r => r.url === `${BASE_URL}/interactions` && r.params.get('page') === '0').flush(page(0, [1, 2]));
      httpMock.expectOne(r => r.url === `${BASE_URL}/interactions` && r.params.get('page') === '1').flush(page(1, [3, 4]));
      httpMock.expectOne(r => r.url === `${BASE_URL}/interactions` && r.params.get('page') === '2').flush(page(2, [5]));

      expect(result.map(i => i.interactionId)).toEqual([1, 2, 3, 4, 5]);
    });

    it('should get interactions by species', () => {
      service.getInteractionsBySpecies(3).subscribe();
      httpMock.expectOne(`${BASE_URL}/interactions/species/3`).flush([]);
    });
  });

  describe('Modules', () => {
    it('should list modules filtered by species', () => {
      service.getModules(1).subscribe();
      const req = httpMock.expectOne(r => r.url === `${BASE_URL}/modules`);
      expect(req.request.params.get('speciesId')).toBe('1');
      req.flush([]);
    });

    it('should update module config with PUT /modules/{id}/config', () => {
      service.updateModuleConfig(7, { volume: 40, currentMode: 'RANDOM' }).subscribe();
      const req = httpMock.expectOne(`${BASE_URL}/modules/7/config`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ volume: 40, currentMode: 'RANDOM' });
      req.flush({});
    });
  });

  describe('Sounds', () => {
    it('should filter sounds by type', () => {
      service.getSounds('Vocal').subscribe();
      const req = httpMock.expectOne(r => r.url === `${BASE_URL}/sounds`);
      expect(req.request.params.get('type')).toBe('Vocal');
      req.flush([]);
    });

    it('should upload multipart form data', () => {
      const formData = new FormData();
      service.uploadSound(formData).subscribe();
      const req = httpMock.expectOne(`${BASE_URL}/sounds`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toBe(formData);
      req.flush({}, { status: 202, statusText: 'Accepted' });
    });

    it('should delete a sound', () => {
      service.deleteSound(4).subscribe();
      const req = httpMock.expectOne(`${BASE_URL}/sounds/4`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null);
    });

    it('should build the sound file URL', () => {
      expect(service.getSoundFileUrl(9)).toBe(`${BASE_URL}/sounds/9/file`);
    });
  });

  describe('Users', () => {
    it('should create a user with role and species', () => {
      const body = { login: 'new', password: 'secret1', role: 'ROLE_CHERCHEUR', isActive: true, speciesIds: [1] };
      service.createUser(body).subscribe();
      const req = httpMock.expectOne(`${BASE_URL}/users`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(body);
      req.flush({});
    });

    it('should update a user', () => {
      service.updateUser(2, { isActive: false }).subscribe();
      const req = httpMock.expectOne(`${BASE_URL}/users/2`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ isActive: false });
      req.flush({});
    });

    it('should update user species with a raw id list', () => {
      service.updateUserSpecies(2, [1, 3]).subscribe();
      const req = httpMock.expectOne(`${BASE_URL}/users/2/species`);
      expect(req.request.body).toEqual([1, 3]);
      req.flush({});
    });

    it('should change a password with only newPassword', () => {
      service.changePassword(2, 'abcdef').subscribe();
      const req = httpMock.expectOne(`${BASE_URL}/users/2/password`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ newPassword: 'abcdef' });
      req.flush({ message: 'ok' });
    });
  });

  describe('Audit logs and exports', () => {
    it('should filter audit logs by user', () => {
      service.getAuditLogs(5).subscribe();
      const req = httpMock.expectOne(r => r.url === `${BASE_URL}/audit-logs`);
      expect(req.request.params.get('userId')).toBe('5');
      req.flush([]);
    });

    it('should request the CSV export as a blob', () => {
      service.exportCsv(1, '2026-11-01T00:00:00', '2026-11-30T23:59:59').subscribe();
      const req = httpMock.expectOne(r => r.url === `${BASE_URL}/exports/csv`);
      expect(req.request.responseType).toBe('blob');
      expect(req.request.params.get('speciesId')).toBe('1');
      expect(req.request.params.get('start')).toBe('2026-11-01T00:00:00');
      expect(req.request.params.get('end')).toBe('2026-11-30T23:59:59');
      req.flush(new Blob(['a,b']));
    });
  });
});
