/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, María Paz MUÑOZ ESPEJO
 * @description Module detail component. Shows a module's state and lets admins and
 * caretakers update its configuration (volume + playback mode) through
 * PUT /modules/{id}/config. Researchers get a read-only view.
 */
import { Component, OnInit, signal, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, ActivatedRoute } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSliderModule } from '@angular/material/slider';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { PageState } from '../../shared/page-state/page-state';
import { ApiService } from '../../../services/api';
import { AuthService } from '../../../services/auth';
import {
  Module,
  MODULE_MODES,
  MODULE_MODE_LABELS,
  MODULE_STATUS_LABELS,
  formatDateTime,
  moduleStatusBadge,
} from '../../../models/interfaces';

@Component({
  selector: 'app-module-detail',
  imports: [
    CommonModule,
    FormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatSliderModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    PageState,
  ],
  templateUrl: './module-detail.html',
  styleUrl: './module-detail.css',
})
export class ModuleDetail implements OnInit {
  private api = inject(ApiService);
  private authService = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  readonly canEdit = this.authService.canEdit;
  readonly modes = MODULE_MODES;
  readonly modeLabels = MODULE_MODE_LABELS;
  readonly statusLabels = MODULE_STATUS_LABELS;
  readonly formatDateTime = formatDateTime;
  readonly statusBadge = moduleStatusBadge;

  module = signal<Module | null>(null);
  isLoading = signal(true);
  isSaving = signal(false);
  loadError = signal('');

  // Editable configuration (regular properties for ngModel binding)
  volume = 50;
  currentMode = 'MANUAL';

  ngOnInit() {
    const id = Number(this.route.snapshot.paramMap.get('id'));

    if (!id || isNaN(id)) {
      this.loadError.set('Identifiant de module invalide.');
      this.isLoading.set(false);
      return;
    }

    this.api.getModuleById(id).subscribe({
      next: (mod) => {
        this.module.set(mod);
        this.volume = mod.volume ?? 50;
        this.currentMode = mod.currentMode ?? 'MANUAL';
        this.isLoading.set(false);
      },
      error: (err) => {
        console.error('Error loading module:', err);
        this.loadError.set('Module introuvable ou accès refusé.');
        this.isLoading.set(false);
      },
    });
  }

  formatVolumeLabel(value: number): string {
    return `${value}%`;
  }

  onSave() {
    const mod = this.module();
    if (!mod) return;

    if (this.volume < 0 || this.volume > 100) {
      alert('Le volume doit être entre 0 et 100');
      return;
    }

    this.isSaving.set(true);
    this.api.updateModuleConfig(mod.moduleId, { volume: this.volume, currentMode: this.currentMode }).subscribe({
      next: (updated) => {
        this.module.set(updated);
        this.isSaving.set(false);
        this.router.navigate(['/modules']);
      },
      error: (err) => {
        console.error('Error saving module configuration:', err);
        this.isSaving.set(false);
        alert(err.error?.message ?? 'Erreur lors de la sauvegarde de la configuration');
      },
    });
  }

  onCancel() {
    this.router.navigate(['/modules']);
  }
}
