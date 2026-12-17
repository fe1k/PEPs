/**
 * Users component (admin only).
 *
 * Features:
 * - User list (login, role, supervised species, active flag)
 * - Create a user (login, password, role, active flag, supervised species)
 * - Edit login / role / active flag / species, and reset the password
 * - Deactivate / reactivate an account (the backend has no hard delete)
 *
 * Roles: ROLE_ADMIN (all species), ROLE_SOIGNEUR (read/write), ROLE_CHERCHEUR (read-only).
 *
 * @author Anas EL HOUDI, María Paz MUÑOZ ESPEJO
 */
import { Component, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { ApiService } from '../../services/api';
import { PageState } from '../shared/page-state/page-state';
import { AuthService } from '../../services/auth';
import { CreateUserDTO, ROLE_LABELS, Species, UpdateUserDTO, UserDTO } from '../../models/interfaces';

const ROLE_ORDER = ['ROLE_ADMIN', 'ROLE_SOIGNEUR', 'ROLE_CHERCHEUR'];
const MIN_PASSWORD_LENGTH = 6;

@Component({
    selector: 'app-users',
    standalone: true,
    imports: [
        CommonModule,
        FormsModule,
        MatCardModule,
        MatTableModule,
        MatButtonModule,
        MatIconModule,
        MatFormFieldModule,
        MatInputModule,
        MatSelectModule,
        MatSlideToggleModule,
        MatTooltipModule,
        MatSnackBarModule,
        PageState,
    ],
    templateUrl: './users.html',
    styleUrl: './users.css'
})
export class Users implements OnInit {

    private api = inject(ApiService);
    private authService = inject(AuthService);
    private snackBar = inject(MatSnackBar);

    readonly roles = ROLE_ORDER;
    readonly roleLabels = ROLE_LABELS;
    /** Admins receive every species in their session. */
    readonly allSpecies = this.authService.supervisedSpecies;
    readonly currentUserId = this.authService.currentUserId;

    users = signal<UserDTO[]>([]);
    isLoading = signal(true);
    loadError = signal('');
    displayedColumns = ['id', 'login', 'role', 'species', 'active', 'actions'];

    showForm = signal(false);
    isEditing = signal(false);
    editingUserId = signal<number | null>(null);

    // Form fields (regular properties for ngModel binding)
    formLogin = '';
    formPassword = '';
    formRole = 'ROLE_SOIGNEUR';
    formIsActive = true;
    formSpeciesIds: number[] = [];
    formError = '';

    ngOnInit(): void {
        this.loadUsers();
    }

    loadUsers(): void {
        this.isLoading.set(true);
        this.loadError.set('');
        this.api.getUsers().subscribe({
            next: (users) => {
                const rank = (u: UserDTO) => {
                    const index = ROLE_ORDER.indexOf(u.role);
                    return index === -1 ? ROLE_ORDER.length : index;
                };
                this.users.set([...users].sort((a, b) =>
                    rank(a) - rank(b) || a.login.localeCompare(b.login)));
                this.isLoading.set(false);
            },
            error: (err) => {
                console.error('Error loading users:', err);
                this.isLoading.set(false);
                this.loadError.set('Impossible de charger les utilisateurs.');
            }
        });
    }

    /** Badge CSS class (see styles.css) for a role. */
    roleBadge(role: string): string {
        switch (role) {
            case 'ROLE_ADMIN': return 'badge-strong';
            case 'ROLE_SOIGNEUR': return 'badge-info';
            case 'ROLE_CHERCHEUR': return 'badge-neutral';
            default: return 'badge-neutral';
        }
    }

    speciesNames(user: UserDTO): string {
        if (user.role === 'ROLE_ADMIN') return 'Toutes';
        const names = (user.supervisedSpecies ?? []).map((s: Species) => s.name);
        return names.length ? names.join(', ') : '—';
    }

    get isAdminRole(): boolean {
        return this.formRole === 'ROLE_ADMIN';
    }

    openCreateForm(): void {
        this.resetForm();
        this.isEditing.set(false);
        this.showForm.set(true);
    }

    openEditForm(user: UserDTO): void {
        this.formLogin = user.login;
        this.formPassword = '';
        this.formRole = user.role;
        this.formIsActive = user.isActive !== false;
        this.formSpeciesIds = (user.supervisedSpecies ?? []).map(s => s.speciesId);
        this.formError = '';
        this.editingUserId.set(user.userId);
        this.isEditing.set(true);
        this.showForm.set(true);
    }

    closeForm(): void {
        this.showForm.set(false);
        this.resetForm();
    }

    private resetForm(): void {
        this.formLogin = '';
        this.formPassword = '';
        this.formRole = 'ROLE_SOIGNEUR';
        this.formIsActive = true;
        this.formSpeciesIds = [];
        this.formError = '';
        this.editingUserId.set(null);
    }

    private validateForm(): boolean {
        if (!this.formLogin.trim()) {
            this.formError = 'Le login est obligatoire';
            return false;
        }
        const passwordRequired = !this.isEditing();
        if ((passwordRequired || this.formPassword) && this.formPassword.length < MIN_PASSWORD_LENGTH) {
            this.formError = `Le mot de passe doit contenir au moins ${MIN_PASSWORD_LENGTH} caractères`;
            return false;
        }
        if (!this.isAdminRole && this.formSpeciesIds.length === 0) {
            this.formError = 'Sélectionnez au moins une espèce supervisée';
            return false;
        }
        this.formError = '';
        return true;
    }

    submitForm(): void {
        if (!this.validateForm()) return;
        if (this.isEditing()) {
            this.updateUser();
        } else {
            this.createUser();
        }
    }

    private createUser(): void {
        const data: CreateUserDTO = {
            login: this.formLogin.trim(),
            password: this.formPassword,
            role: this.formRole,
            isActive: this.formIsActive,
            speciesIds: this.isAdminRole ? [] : this.formSpeciesIds,
        };

        this.api.createUser(data).subscribe({
            next: () => {
                this.snackBar.open('Utilisateur créé avec succès', 'Fermer', { duration: 3000 });
                this.closeForm();
                this.loadUsers();
            },
            error: (err) => {
                console.error('Error creating user:', err);
                this.snackBar.open(err.error?.message ?? 'Erreur lors de la création', 'Fermer', { duration: 4000 });
            }
        });
    }

    private updateUser(): void {
        const id = this.editingUserId();
        if (!id) return;

        const data: UpdateUserDTO = {
            login: this.formLogin.trim(),
            role: this.formRole,
            isActive: this.formIsActive,
            speciesIds: this.isAdminRole ? [] : this.formSpeciesIds,
        };
        const newPassword = this.formPassword;

        this.api.updateUser(id, data).subscribe({
            next: () => {
                if (newPassword) {
                    this.api.changePassword(id, newPassword).subscribe({
                        next: () => this.onUserSaved(),
                        error: (err) => this.snackBar.open(
                            err.error?.message ?? 'Utilisateur modifié, mais erreur sur le mot de passe',
                            'Fermer', { duration: 4000 }),
                    });
                } else {
                    this.onUserSaved();
                }
            },
            error: (err) => {
                console.error('Error updating user:', err);
                this.snackBar.open(err.error?.message ?? 'Erreur lors de la modification', 'Fermer', { duration: 4000 });
            }
        });
    }

    private onUserSaved(): void {
        this.snackBar.open('Utilisateur modifié avec succès', 'Fermer', { duration: 3000 });
        this.closeForm();
        this.loadUsers();
    }

    /** Deactivates or reactivates an account (the backend keeps users for audit purposes). */
    toggleActive(user: UserDTO): void {
        const activate = user.isActive === false;
        const verb = activate ? 'réactiver' : 'désactiver';
        if (!confirm(`Voulez-vous ${verb} l'utilisateur "${user.login}" ?`)) return;

        this.api.updateUser(user.userId, { isActive: activate }).subscribe({
            next: () => {
                this.snackBar.open(activate ? 'Utilisateur réactivé' : 'Utilisateur désactivé', 'Fermer', { duration: 3000 });
                this.loadUsers();
            },
            error: (err) => {
                console.error('Error toggling user:', err);
                this.snackBar.open(err.error?.message ?? 'Erreur lors de la modification', 'Fermer', { duration: 4000 });
            }
        });
    }
}
