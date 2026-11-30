import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { Account } from './account';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { createAuthMock } from '../../testing/auth-mock';

async function setup(role: string) {
  const api = jasmine.createSpyObj<ApiService>('ApiService', ['changePassword']);
  api.changePassword.and.returnValue(of({ message: 'ok' }));
  await TestBed.configureTestingModule({
    imports: [Account],
    providers: [
      { provide: ApiService, useValue: api },
      { provide: AuthService, useValue: createAuthMock(role, undefined, 4) },
      provideNoopAnimations(),
    ],
  }).compileComponents();
  const fixture = TestBed.createComponent(Account);
  fixture.detectChanges();
  return { fixture, component: fixture.componentInstance, api };
}

describe('Account', () => {
  it('should show role label and supervised species', async () => {
    const { fixture } = await setup('ROLE_SOIGNEUR');
    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Soigneur');
    expect(text).toContain('Macaws, Dolphins');
  });

  it('should tell non-admins to contact an administrator', async () => {
    const { fixture } = await setup('ROLE_CHERCHEUR');
    expect(fixture.nativeElement.textContent).toContain('contactez un administrateur');
    expect(fixture.nativeElement.querySelector('form')).toBeNull();
  });

  it('should validate length and confirmation', async () => {
    const { component, api } = await setup('ROLE_ADMIN');
    component.newPassword.set('123');
    component.confirmPassword.set('123');
    component.submitPasswordChange();
    expect(component.error()).toContain('6');
    component.newPassword.set('abcdef');
    component.confirmPassword.set('abcdeg');
    component.submitPasswordChange();
    expect(component.error()).toContain('correspondent');
    expect(api.changePassword).not.toHaveBeenCalled();
  });

  it('should let an admin change their own password', async () => {
    const { component, api } = await setup('ROLE_ADMIN');
    component.newPassword.set('abcdef');
    component.confirmPassword.set('abcdef');
    component.submitPasswordChange();
    expect(api.changePassword).toHaveBeenCalledWith(4, 'abcdef');
    expect(component.newPassword()).toBe('');
  });
});
