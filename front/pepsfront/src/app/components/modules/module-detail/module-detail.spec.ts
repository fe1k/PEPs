import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { ActivatedRoute, Router, convertToParamMap } from '@angular/router';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { ModuleDetail } from './module-detail';
import { ApiService } from '../../../services/api';
import { AuthService } from '../../../services/auth';
import { Module } from '../../../models/interfaces';
import { createAuthMock } from '../../../testing/auth-mock';

const MODULE: Module = {
  moduleId: 5, name: 'Module Ara 1', ipAddress: '192.168.1.10', status: 'ONLINE',
  batteryLevel: 80, volume: 30, currentMode: 'SEQUENTIAL', isActive: true, lastSeenAt: null,
  speciesId: 1, speciesName: 'Macaws', playlistId: null, playlistName: null,
};

async function setup(role: string, moduleResponse = of(MODULE)) {
  const api = jasmine.createSpyObj<ApiService>('ApiService', ['getModuleById', 'updateModuleConfig']);
  api.getModuleById.and.returnValue(moduleResponse);
  api.updateModuleConfig.and.returnValue(of({ ...MODULE, volume: 70, currentMode: 'MANUAL' }));
  const router = jasmine.createSpyObj<Router>('Router', ['navigate']);

  await TestBed.configureTestingModule({
    imports: [ModuleDetail],
    providers: [
      { provide: ApiService, useValue: api },
      { provide: AuthService, useValue: createAuthMock(role) },
      { provide: Router, useValue: router },
      { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: '5' }) } } },
      provideNoopAnimations(),
    ],
  }).compileComponents();

  const fixture: ComponentFixture<ModuleDetail> = TestBed.createComponent(ModuleDetail);
  fixture.detectChanges();
  return { fixture, component: fixture.componentInstance, api, router };
}

describe('ModuleDetail', () => {
  it('should load the module and prefill the config', async () => {
    const { component, api } = await setup('ROLE_SOIGNEUR');
    expect(api.getModuleById).toHaveBeenCalledWith(5);
    expect(component.volume).toBe(30);
    expect(component.currentMode).toBe('SEQUENTIAL');
  });

  it('should save volume and mode through the config endpoint', async () => {
    const { component, api, router } = await setup('ROLE_SOIGNEUR');
    component.volume = 70;
    component.currentMode = 'MANUAL';
    component.onSave();
    expect(api.updateModuleConfig).toHaveBeenCalledWith(5, { volume: 70, currentMode: 'MANUAL' });
    expect(router.navigate).toHaveBeenCalledWith(['/modules']);
  });

  it('should hide the save button for researchers', async () => {
    const { fixture } = await setup('ROLE_CHERCHEUR');
    expect(fixture.nativeElement.textContent).not.toContain('Sauvegarder');
    expect(fixture.nativeElement.textContent).toContain('Retour');
  });

  it('should show an error when the module cannot be loaded', async () => {
    const { component } = await setup('ROLE_SOIGNEUR', throwError(() => ({ status: 403 })));
    expect(component.loadError()).toContain('accès refusé');
  });
});
