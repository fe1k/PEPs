import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { Users } from './users';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { UserDTO } from '../../models/interfaces';
import { createAuthMock } from '../../testing/auth-mock';

const USERS: UserDTO[] = [
  { userId: 3, login: 'zoe', role: 'ROLE_CHERCHEUR', isActive: true, createdAt: null, updatedAt: null,
    supervisedSpecies: [{ speciesId: 3, name: 'Dolphins', description: null }] },
  { userId: 1, login: 'admin', role: 'ROLE_ADMIN', isActive: true, createdAt: null, updatedAt: null, supervisedSpecies: [] },
  { userId: 2, login: 'ana', role: 'ROLE_SOIGNEUR', isActive: false, createdAt: null, updatedAt: null,
    supervisedSpecies: [{ speciesId: 1, name: 'Macaws', description: null }] },
];

describe('Users', () => {
  let component: Users;
  let fixture: ComponentFixture<Users>;
  let api: jasmine.SpyObj<ApiService>;

  beforeEach(async () => {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['getUsers', 'createUser', 'updateUser', 'changePassword']);
    api.getUsers.and.returnValue(of(USERS));
    api.createUser.and.returnValue(of(USERS[0]));
    api.updateUser.and.returnValue(of(USERS[0]));
    api.changePassword.and.returnValue(of({ message: 'ok' }));

    await TestBed.configureTestingModule({
      imports: [Users],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: createAuthMock('ROLE_ADMIN', undefined, 1) },
        provideNoopAnimations(),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Users);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should sort users by role then login', () => {
    expect(component.users().map(u => u.login)).toEqual(['admin', 'ana', 'zoe']);
  });

  it('should describe supervised species', () => {
    expect(component.speciesNames(USERS[1])).toBe('Toutes');
    expect(component.speciesNames(USERS[0])).toBe('Dolphins');
  });

  it('should require at least one species for non-admin roles', () => {
    component.openCreateForm();
    component.formLogin = 'new';
    component.formPassword = 'secret1';
    component.formRole = 'ROLE_SOIGNEUR';
    component.submitForm();
    expect(component.formError).toContain('espèce');
    expect(api.createUser).not.toHaveBeenCalled();
  });

  it('should enforce the 6-character password minimum', () => {
    component.openCreateForm();
    component.formLogin = 'new';
    component.formPassword = '123';
    component.formSpeciesIds = [1];
    component.submitForm();
    expect(component.formError).toContain('6');
  });

  it('should create a user with role and species', () => {
    component.openCreateForm();
    component.formLogin = ' new ';
    component.formPassword = 'secret1';
    component.formRole = 'ROLE_CHERCHEUR';
    component.formSpeciesIds = [1, 3];
    component.submitForm();
    expect(api.createUser).toHaveBeenCalledWith({
      login: 'new', password: 'secret1', role: 'ROLE_CHERCHEUR', isActive: true, speciesIds: [1, 3],
    });
  });

  it('should update a user and reset the password when provided', () => {
    component.openEditForm(USERS[2]);
    expect(component.formSpeciesIds).toEqual([1]);
    component.formPassword = 'newpass';
    component.submitForm();
    expect(api.updateUser).toHaveBeenCalledWith(2, {
      login: 'ana', role: 'ROLE_SOIGNEUR', isActive: false, speciesIds: [1],
    });
    expect(api.changePassword).toHaveBeenCalledWith(2, 'newpass');
  });

  it('should not call the password endpoint when the field is empty', () => {
    component.openEditForm(USERS[0]);
    component.submitForm();
    expect(api.updateUser).toHaveBeenCalled();
    expect(api.changePassword).not.toHaveBeenCalled();
  });

  it('should toggle the active flag instead of deleting', () => {
    spyOn(window, 'confirm').and.returnValue(true);
    component.toggleActive(USERS[2]);
    expect(api.updateUser).toHaveBeenCalledWith(2, { isActive: true });
  });
});
