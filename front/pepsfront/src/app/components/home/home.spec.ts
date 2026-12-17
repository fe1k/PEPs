import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { Home } from './home';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { createAuthMock } from '../../testing/auth-mock';
import { Module, StatCard } from '../../models/interfaces';

function module(id: number, speciesId: number | null, speciesName: string | null, status: string, battery: number | null): Module {
  return {
    moduleId: id, name: `Module ${id}`, ipAddress: null, status, batteryLevel: battery, volume: 50,
    currentMode: 'MANUAL', isActive: true, lastSeenAt: null, speciesId, speciesName,
    playlistId: null, playlistName: null,
  };
}

const MODULES: Module[] = [
  module(1, 1, 'Macaws', 'OFFLINE', 12),
  module(2, 3, 'Dolphins', 'ONLINE', 87),
  module(3, 3, 'Dolphins', 'ONLINE', 90),
];

describe('Home', () => {
  let fixture: ComponentFixture<Home>;
  let component: Home;
  let api: jasmine.SpyObj<ApiService>;

  async function setup(modules = of(MODULES)) {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['getModules', 'getDashboardStats']);
    api.getModules.and.returnValue(modules);
    api.getDashboardStats.and.callFake((speciesId?: number | null) =>
      of({ totalInteractions: speciesId === 3 ? 87 : 55, activeModules: 0, lastInteraction: '' } as StatCard));

    await TestBed.configureTestingModule({
      imports: [Home],
      providers: [
        provideRouter([]),
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: createAuthMock() },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Home);
    component = fixture.componentInstance;
    fixture.detectChanges();
  }

  it('should build one card per species, sorted by name', async () => {
    await setup();
    expect(component.species().map(s => s.name)).toEqual(['Dolphins', 'Macaws']);
    const dolphins = component.species()[0];
    expect(dolphins.modulesOnline).toBe(2);
    expect(dolphins.modulesTotal).toBe(2);
    expect(dolphins.interactionsToday).toBe(87);
  });

  it("should ask for today's interactions per species", async () => {
    await setup();
    expect(api.getDashboardStats).toHaveBeenCalledTimes(2);
    const [, start, end] = api.getDashboardStats.calls.mostRecent().args;
    expect(start).toMatch(/T00:00:00$/);
    expect(end).toMatch(/T23:59:59$/);
  });

  it('should warn about offline modules and low batteries', async () => {
    await setup();
    expect(component.offlineCount()).toBe(1);
    expect(component.lowBatteryCount()).toBe(1);
    const alert = fixture.nativeElement.querySelector('.home-alert') as HTMLElement;
    expect(alert.textContent).toContain('1 module à vérifier');
    expect(alert.textContent).toContain('1 batterie faible');
  });

  it('should hide the warning when every module is fine', async () => {
    await setup(of([module(2, 3, 'Dolphins', 'ONLINE', 87)]));
    expect(fixture.nativeElement.querySelector('.home-alert')).toBeNull();
  });

  it('should list supervised species that have no module yet', async () => {
    await setup(of([]));
    const macaws = component.species().find(s => s.name === 'Macaws');
    expect(macaws?.modulesTotal).toBe(0);
  });

  it('should show an error when modules cannot be loaded', async () => {
    await setup(throwError(() => new Error('down')));
    expect(component.loadError()).toBeTruthy();
    expect(fixture.nativeElement.querySelector('app-page-state')).toBeTruthy();
  });

  it('should always show the quick links', async () => {
    await setup();
    const tiles = fixture.nativeElement.querySelectorAll('.quick-tile');
    expect(tiles.length).toBe(4);
  });
});
