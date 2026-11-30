/**
 * Account Component - shows the current user's profile (login, role, supervised species).
 *
 * Password changes go through PUT /users/{id}/password, which the backend restricts to
 * ROLE_ADMIN: admins can change their own password here, other users must ask an admin.
 *
 * @author Anas EL HOUDI, María Paz MUÑOZ ESPEJO
 */
import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { ROLE_LABELS } from '../../models/interfaces';

const MIN_PASSWORD_LENGTH = 6;

@Component({
    selector: 'app-account',
    standalone: true,
    imports: [
        CommonModule,
        FormsModule,
        MatCardModule,
        MatFormFieldModule,
        MatInputModule,
        MatButtonModule,
        MatIconModule,
        MatSnackBarModule,
    ],
    templateUrl: './account.html',
    styleUrls: ['./account.css'],
})
export class Account {
    private api = inject(ApiService);
    private authService = inject(AuthService);
    private snackBar = inject(MatSnackBar);

    readonly minPasswordLength = MIN_PASSWORD_LENGTH;

    newPassword = signal('');
    confirmPassword = signal('');

    isLoading = signal(false);
    showNewPassword = signal(false);
    showConfirmPassword = signal(false);
    error = signal('');

    userLogin = this.authService.currentLogin;
    userRole = this.authService.currentRole;
    isAdmin = this.authService.isAdmin;
    supervisedSpecies = this.authService.supervisedSpecies;

    get roleLabel(): string {
        return ROLE_LABELS[this.userRole()] ?? this.userRole();
    }

    get speciesLabel(): string {
        if (this.isAdmin()) return 'Toutes les espèces';
        const names = this.supervisedSpecies().map(s => s.name);
        return names.length ? names.join(', ') : 'Aucune';
    }

    submitPasswordChange() {
        this.error.set('');

        if (!this.newPassword() || !this.confirmPassword()) {
            this.error.set('Tous les champs sont obligatoires');
            return;
        }
        if (this.newPassword().length < MIN_PASSWORD_LENGTH) {
            this.error.set(`Le mot de passe doit contenir au moins ${MIN_PASSWORD_LENGTH} caractères`);
            return;
        }
        if (this.newPassword() !== this.confirmPassword()) {
            this.error.set('Les mots de passe ne correspondent pas');
            return;
        }

        const userId = this.authService.currentUserId();
        if (!userId) {
            this.error.set('Utilisateur non connecté');
            return;
        }

        this.isLoading.set(true);
        this.api.changePassword(userId, this.newPassword()).subscribe({
            next: () => {
                this.isLoading.set(false);
                this.snackBar.open('Mot de passe modifié avec succès', 'OK', { duration: 3000 });
                this.newPassword.set('');
                this.confirmPassword.set('');
            },
            error: (err) => {
                this.isLoading.set(false);
                this.error.set(err.error?.message ?? 'Erreur lors du changement de mot de passe');
            }
        });
    }

    toggleShowNewPassword() {
        this.showNewPassword.update(v => !v);
    }

    toggleShowConfirmPassword() {
        this.showConfirmPassword.update(v => !v);
    }
}
