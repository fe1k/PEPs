import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Router } from '@angular/router';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { ModulesList } from './modules-list';
import { ApiService } from '../../../services/api';
import { AuthService } from '../../../services/auth';
import { Module } from '../../../models/interfaces';
import { createAuthMock } from '../../../testing/auth-mock';

const MODULE: Module = {
  moduleId: 5, name: 'Module Ara 1', ipAddress: '192.168.1.10', status: 'ONLINE',
  batteryLevel: 80, volume: 50, currentMode: 'RANDOM', isActive: true, lastSeenAt: null,
  speciesId: 1, speciesName: 'Macaws', playlistId: 2, playlistName: 'Playlist Aras',
};

describe('ModulesList', () => {
  let component: ModulesList;
  let fixture: ComponentFixture<ModulesList>;
  let api: jasmine.SpyObj<ApiService>;
  let router: jasmine.SpyObj<Router>;

  beforeEach(async () => {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['getModules']);
    api.getModules.and.returnValue(of([MODULE]));
    router = jasmine.createSpyObj<Router>('Router', ['navigate']);

    await TestBed.configureTestingModule({
      imports: [ModulesList],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: createAuthMock() },
        { provide: Router, useValue: router },
        provideNoopAnimations(),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ModulesList);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should load modules for all visible species', () => {
    expect(api.getModules).toHaveBeenCalledWith(null);
    expect(component.modules().length).toBe(1);
  });

  it('should render the new module fields', () => {
    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Module Ara 1');
    expect(text).toContain('Macaws');
    expect(text).toContain('En ligne');
    expect(text).toContain('80 %');
    expect(text).toContain('Aléatoire');
    expect(text).toContain('Playlist Aras');
  });

  it('should reload when the species filter changes', () => {
    component.onSpeciesChange(3);
    expect(api.getModules).toHaveBeenCalledWith(3);
  });

  it('should navigate to the module detail', () => {
    component.onModuleClick(MODULE);
    expect(router.navigate).toHaveBeenCalledWith(['/modules', 5]);
  });

  it('should no longer offer module creation', () => {
    expect(fixture.nativeElement.textContent).not.toContain('Ajouter un module');
  });
});
