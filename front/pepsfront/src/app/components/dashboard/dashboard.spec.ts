import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { Dashboard } from './dashboard';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { createAuthMock } from '../../testing/auth-mock';

describe('Dashboard', () => {
  let component: Dashboard;
  let fixture: ComponentFixture<Dashboard>;
  let api: jasmine.SpyObj<ApiService>;

  beforeEach(async () => {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['getDashboardStats', 'getDailyStats']);
    api.getDashboardStats.and.returnValue(of({ totalInteractions: 100, activeModules: 10, lastInteraction: '2026-11-30' }));
    api.getDailyStats.and.returnValue(of([{ time: '8h', count: 10 }]));

    await TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: createAuthMock() },
        provideNoopAnimations(),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should load stats for all visible species on init', () => {
    expect(api.getDashboardStats).toHaveBeenCalledWith(null, jasmine.any(String), jasmine.any(String));
    expect(component.stats().totalInteractions).toBe(100);
  });

  it('should send ISO LocalDateTime boundaries', () => {
    const [, start, end] = api.getDashboardStats.calls.mostRecent().args;
    expect(start).toMatch(/^\d{4}-\d{2}-\d{2}T00:00:00$/);
    expect(end).toMatch(/^\d{4}-\d{2}-\d{2}T23:59:59$/);
  });

  it('should reload with the selected species', () => {
    component.onSpeciesChange(3);
    expect(api.getDashboardStats).toHaveBeenCalledWith(3, jasmine.any(String), jasmine.any(String));
    expect(api.getDailyStats).toHaveBeenCalledWith(3, jasmine.any(String), jasmine.any(String));
  });

  it('should show the species filter when several species are visible', () => {
    expect(fixture.nativeElement.textContent).toContain('Filtrer par espèce');
  });

  it('should change period and reload data', () => {
    spyOn(component, 'loadData').and.callThrough();
    component.onPeriodChange('week');
    expect(component.selectedPeriod).toBe('week');
    expect(component.loadData).toHaveBeenCalled();
  });

  it('should format labels correctly', () => {
    component.selectedPeriod = 'today';
    expect(component.formatLabel('8h')).toBe('8h');
    component.selectedPeriod = 'week';
    expect(component.formatLabel('2024-10-25')).toBe('25/10');
  });

  it('should scale bars against the highest count of the period', () => {
    component.dailyChartData.set([{ time: '8h', count: 50 }, { time: '9h', count: 200 }, { time: '10h', count: 0 }]);
    expect(component.barHeight(200)).toBe(100);
    expect(component.barHeight(50)).toBe(25);
    expect(component.barHeight(0)).toBe(0);
  });

  it('should keep small non-zero bars visible', () => {
    component.dailyChartData.set([{ time: '8h', count: 1 }, { time: '9h', count: 1000 }]);
    expect(component.barHeight(1)).toBe(2);
  });

  it('should request 7 days including today for the week period', () => {
    component.selectedPeriod = 'week';
    const { start, end } = component.getPeriodDates();
    const days = Math.round((new Date(end).getTime() - new Date(start).getTime()) / 86_400_000);
    expect(days).toBe(7);
  });

  it('should paginate monthly data', () => {
    component.dailyChartData.set(Array.from({ length: 20 }, (_, i) => ({ time: `2024-01-${i + 1}`, count: i })));
    component.selectedPeriod = 'month';
    expect(component.paginatedChartData.length).toBe(7);
    expect(component.hasPreviousPage()).toBeTrue();
    component.previousPage();
    expect(component.visibleWeekIndex).toBe(1);
    component.nextPage();
    expect(component.visibleWeekIndex).toBe(0);
  });
});

describe('Dashboard with a single species', () => {
  it('should hide the species filter', async () => {
    const api = jasmine.createSpyObj<ApiService>('ApiService', ['getDashboardStats', 'getDailyStats']);
    api.getDashboardStats.and.returnValue(of({ totalInteractions: 0, activeModules: 0, lastInteraction: '' }));
    api.getDailyStats.and.returnValue(of([]));
    await TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: createAuthMock('ROLE_CHERCHEUR', [{ speciesId: 1, name: 'Macaws', description: null }]) },
        provideNoopAnimations(),
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(Dashboard);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).not.toContain('Filtrer par espèce');
  });
});
