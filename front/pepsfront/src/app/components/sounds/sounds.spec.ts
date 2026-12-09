import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { of } from 'rxjs';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { Sounds, PROCESSING_POLL_MS, MAX_PROCESSING_POLLS } from './sounds';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { Sound } from '../../models/interfaces';
import { createAuthMock } from '../../testing/auth-mock';

const SOUNDS: Sound[] = [
  { soundId: 1, name: 'Cri Ara Bleu', soundType: 'Vocal', extension: 'mp3', durationSeconds: 75, ready: true, createdAt: null },
  { soundId: 2, name: 'Pluie Amazonienne', soundType: 'Naturelle', extension: 'wav', durationSeconds: null, ready: false, createdAt: null },
];

async function setup(role: string) {
  const api = jasmine.createSpyObj<ApiService>('ApiService', ['getSounds', 'deleteSound', 'getSoundFileUrl']);
  api.getSounds.and.returnValue(of(SOUNDS));
  api.deleteSound.and.returnValue(of(undefined));
  await TestBed.configureTestingModule({
    imports: [Sounds],
    providers: [
      { provide: ApiService, useValue: api },
      { provide: AuthService, useValue: createAuthMock(role) },
      provideNoopAnimations(),
    ],
  }).compileComponents();
  const fixture: ComponentFixture<Sounds> = TestBed.createComponent(Sounds);
  fixture.detectChanges();
  return { fixture, component: fixture.componentInstance, api };
}

describe('Sounds', () => {
  it('should load sounds and derive the type filters', async () => {
    const { component } = await setup('ROLE_SOIGNEUR');
    expect(component.sounds().length).toBe(2);
    expect(component.soundTypes()).toEqual(['Naturelle', 'Vocal']);
  });

  it('should filter by type', async () => {
    const { component } = await setup('ROLE_SOIGNEUR');
    component.setSoundTypeFilter('Vocal');
    expect(component.filteredSounds().map(s => s.soundId)).toEqual([1]);
    component.setSoundTypeFilter(component.allTypes);
    expect(component.filteredSounds().length).toBe(2);
  });

  it('should format durations', async () => {
    const { component } = await setup('ROLE_SOIGNEUR');
    expect(component.formatDuration(75)).toBe('1:15');
    expect(component.formatDuration(null)).toBe('—');
  });

  it('should flag sounds still being processed', async () => {
    const { fixture } = await setup('ROLE_SOIGNEUR');
    expect(fixture.nativeElement.textContent).toContain('en cours de traitement');
  });

  it('should delete a sound after confirmation', async () => {
    const { component, api } = await setup('ROLE_SOIGNEUR');
    spyOn(window, 'confirm').and.returnValue(true);
    component.deleteSound(SOUNDS[0]);
    expect(api.deleteSound).toHaveBeenCalledWith(1);
    expect(component.sounds().map(s => s.soundId)).toEqual([2]);
  });

  it('should hide add/delete for researchers', async () => {
    const { fixture } = await setup('ROLE_CHERCHEUR');
    expect(fixture.nativeElement.textContent).not.toContain('Ajouter un son');
    expect(fixture.nativeElement.querySelector('button[color="warn"]')).toBeNull();
  });
});

describe('Sounds processing refresh', () => {
  it('should refresh the list until every sound is ready', fakeAsync(() => {
    const ready = SOUNDS.map(s => ({ ...s, ready: true }));
    const api = jasmine.createSpyObj<ApiService>('ApiService', ['getSounds', 'deleteSound', 'getSoundFileUrl']);
    api.getSounds.and.returnValues(of(SOUNDS), of(ready));
    TestBed.configureTestingModule({
      imports: [Sounds],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: createAuthMock('ROLE_ADMIN') },
        provideNoopAnimations(),
      ],
    });
    const fixture = TestBed.createComponent(Sounds);
    fixture.detectChanges();
    expect(api.getSounds).toHaveBeenCalledTimes(1);

    tick(PROCESSING_POLL_MS);
    expect(api.getSounds).toHaveBeenCalledTimes(2);
    expect(fixture.componentInstance.sounds().every(s => s.ready)).toBeTrue();

    tick(PROCESSING_POLL_MS * 3);
    expect(api.getSounds).toHaveBeenCalledTimes(2);
    fixture.destroy();
  }));

  it('should give up after the maximum number of refreshes', fakeAsync(() => {
    const api = jasmine.createSpyObj<ApiService>('ApiService', ['getSounds', 'deleteSound', 'getSoundFileUrl']);
    api.getSounds.and.returnValue(of(SOUNDS));
    TestBed.configureTestingModule({
      imports: [Sounds],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: createAuthMock('ROLE_ADMIN') },
        provideNoopAnimations(),
      ],
    });
    const fixture = TestBed.createComponent(Sounds);
    fixture.detectChanges();

    tick(PROCESSING_POLL_MS * (MAX_PROCESSING_POLLS + 5));
    expect(api.getSounds).toHaveBeenCalledTimes(MAX_PROCESSING_POLLS + 1);
    fixture.destroy();
  }));
});
