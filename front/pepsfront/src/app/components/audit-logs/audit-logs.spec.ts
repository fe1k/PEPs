import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { AuditLogsComponent } from './audit-logs';
import { ApiService } from '../../services/api';
import { AuditLog } from '../../models/interfaces';

const LOGS: AuditLog[] = [
  { logId: 10, action: 'UPDATE_CONFIG', entityType: 'IoTModule', entityId: 101, details: 'Updated volume',
    loggedAt: '2026-11-30T11:00:00', userId: 2, userLogin: 'ana' },
  { logId: 11, action: 'LOGIN_FAILED', entityType: null, entityId: null, details: 'Failed login',
    loggedAt: [2026, 11, 30, 11, 5], userId: null, userLogin: null },
  { logId: 12, action: 'UPLOAD', entityType: 'Sound', entityId: 7, details: 'Queued sound',
    loggedAt: '2026-11-30T12:00:00', userId: 2, userLogin: 'ana' },
];

describe('AuditLogsComponent', () => {
  let component: AuditLogsComponent;
  let fixture: ComponentFixture<AuditLogsComponent>;
  let api: jasmine.SpyObj<ApiService>;

  beforeEach(async () => {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['getAuditLogs', 'getUsers']);
    api.getAuditLogs.and.returnValue(of(LOGS));
    api.getUsers.and.returnValue(of([]));
    await TestBed.configureTestingModule({
      imports: [AuditLogsComponent],
      providers: [{ provide: ApiService, useValue: api }, provideNoopAnimations()],
    }).compileComponents();
    fixture = TestBed.createComponent(AuditLogsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should load all logs on init', () => {
    expect(api.getAuditLogs).toHaveBeenCalledWith(null);
    expect(component.logs().length).toBe(3);
  });

  it('should filter by user on the server', () => {
    component.selectedUserId = 2;
    component.onUserFilterChange();
    expect(api.getAuditLogs).toHaveBeenCalledWith(2);
  });

  it('should filter by entity type on the client', () => {
    expect(component.entityTypes()).toEqual(['IoTModule', 'Sound']);
    component.onEntityFilterChange('Sound');
    expect(component.filteredLogs().map(l => l.logId)).toEqual([12]);
  });

  it('should label system events and format entities', () => {
    expect(fixture.nativeElement.textContent).toContain('Système');
    expect(component.formatEntityInfo(LOGS[0])).toBe('IoTModule #101');
    expect(component.formatEntityInfo(LOGS[1])).toBe('—');
  });

  it('should classify actions', () => {
    expect(component.getActionClass('UPLOAD')).toBe('action-create');
    expect(component.getActionClass('UPDATE_CONFIG')).toBe('action-update');
    expect(component.getActionClass('LOGIN_FAILED')).toBe('action-delete');
  });
});
