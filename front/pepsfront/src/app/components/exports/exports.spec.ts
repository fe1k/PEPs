import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { Exports } from './exports';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { createAuthMock } from '../../testing/auth-mock';

describe('Exports', () => {
  let component: Exports;
  let fixture: ComponentFixture<Exports>;
  let api: jasmine.SpyObj<ApiService>;

  beforeEach(async () => {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['exportCsv']);
    api.exportCsv.and.returnValue(of(new Blob(['a,b'])));
    await TestBed.configureTestingModule({
      imports: [Exports],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: createAuthMock() },
        provideNoopAnimations(),
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(Exports);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should preselect the first supervised species', () => {
    expect(component.selectedSpeciesId).toBe(1);
  });

  it('should reject an inverted date range', () => {
    component.startDate = '2026-11-30';
    component.endDate = '2026-11-01';
    component.exportCsv();
    expect(component.error()).toContain('postérieure');
    expect(api.exportCsv).not.toHaveBeenCalled();
  });

  it('should export the whole days of the range', () => {
    spyOn(URL, 'createObjectURL').and.returnValue('blob:x');
    spyOn(URL, 'revokeObjectURL');
    spyOn(HTMLAnchorElement.prototype, 'click');
    component.startDate = '2026-11-01';
    component.endDate = '2026-11-30';
    component.exportCsv();
    expect(api.exportCsv).toHaveBeenCalledWith(1, '2026-11-01T00:00:00', '2026-11-30T23:59:59');
  });
});
