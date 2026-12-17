import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { Interactions } from './interactions';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { Interaction, toLocalIso } from '../../models/interfaces';
import { createAuthMock } from '../../testing/auth-mock';

function interaction(id: number, triggeredAt: string | number[]): Interaction {
  return {
    interactionId: id, interactionType: 'TOUCH', triggeredAt,
    moduleId: 1, moduleName: 'Module A', speciesId: 1, speciesName: 'Macaws',
    soundId: 2, soundName: 'Cri Ara Bleu',
  };
}

describe('Interactions', () => {
  let component: Interactions;
  let fixture: ComponentFixture<Interactions>;
  let api: jasmine.SpyObj<ApiService>;

  const now = new Date();
  const twoDaysAgo = new Date(now.getTime() - 2 * 24 * 3600 * 1000);
  const old = new Date(now.getTime() - 30 * 24 * 3600 * 1000);
  const data = [
    interaction(1, toLocalIso(old)),
    interaction(2, toLocalIso(now)),
    interaction(3, [twoDaysAgo.getFullYear(), twoDaysAgo.getMonth() + 1, twoDaysAgo.getDate(), 10, 0]),
  ];

  beforeEach(async () => {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['getAllInteractions', 'getInteractionsBySpecies']);
    api.getAllInteractions.and.returnValue(of(data));
    api.getInteractionsBySpecies.and.returnValue(of([data[1]]));

    await TestBed.configureTestingModule({
      imports: [Interactions],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: createAuthMock() },
        provideNoopAnimations(),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Interactions);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should load every interaction and sort newest first', () => {
    expect(api.getAllInteractions).toHaveBeenCalled();
    expect(component.interactions().map(i => i.interactionId)).toEqual([2, 3, 1]);
    expect(component.totalElements()).toBe(3);
  });

  it('should accept both ISO strings and Jackson date arrays', () => {
    component.setFilter('week');
    expect(component.filteredInteractions().map(i => i.interactionId)).toEqual([2, 3]);
  });

  it('should filter today', () => {
    component.setFilter('today');
    expect(component.filteredInteractions().map(i => i.interactionId)).toEqual([2]);
  });

  it('should paginate the table and go back to the first page when the filter changes', () => {
    const many = Array.from({ length: 60 }, (_, i) => interaction(100 + i, toLocalIso(now)));
    component.interactions.set(many);
    expect(component.pagedInteractions().length).toBe(25);
    component.onPage({ pageIndex: 2, pageSize: 25, length: 60 });
    expect(component.pagedInteractions().length).toBe(10);
    component.setFilter('today');
    expect(component.pageIndex()).toBe(0);
  });

  it('should use the species endpoint when a species is selected', () => {
    component.onSpeciesChange(1);
    expect(api.getInteractionsBySpecies).toHaveBeenCalledWith(1);
    expect(component.interactions().length).toBe(1);
  });

  it('should render species, module and sound names', () => {
    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Macaws');
    expect(text).toContain('Module A');
    expect(text).toContain('Cri Ara Bleu');
  });
});
