/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, Santiago Alexander RODRIGUEZ TRIANA, María Paz MUÑOZ ESPEJO
 * @description Modules list component. Displays the IoT modules visible to the current user.
 *
 * Species scoping:
 * - The backend only returns modules of the user's supervised species (admins see all)
 * - Users with several visible species can narrow the list to one species
 *
 * Modules are provisioned on the backend side: the UI only lists and configures them.
 * Navigation: uses Angular Router — no Output events to parent.
 */
import { Component, OnInit, signal, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { ApiService } from '../../../services/api';
import { AuthService } from '../../../services/auth';
import { Module, MODULE_MODE_LABELS, MODULE_STATUS_LABELS, formatDateTime, moduleStatusBadge } from '../../../models/interfaces';
import { FormsModule } from '@angular/forms';
import { MatSelectModule } from '@angular/material/select';
import { MatFormFieldModule } from '@angular/material/form-field';
import { PageState } from '../../shared/page-state/page-state';

@Component({
  selector: 'app-modules-list',
  imports: [CommonModule, MatCardModule, MatButtonModule, MatIconModule, FormsModule, MatSelectModule, MatFormFieldModule, PageState],
  templateUrl: './modules-list.html',
  styleUrl: './modules-list.css',
})
export class ModulesList implements OnInit {
  private api = inject(ApiService);
  private authService = inject(AuthService);
  private router = inject(Router);

  readonly speciesOptions = this.authService.supervisedSpecies;
  readonly statusLabels = MODULE_STATUS_LABELS;
  readonly modeLabels = MODULE_MODE_LABELS;
  readonly formatDateTime = formatDateTime;
  readonly statusBadge = moduleStatusBadge;

  // Species filter: null = all visible species
  selectedSpeciesId: number | null = null;

  modules = signal<Module[]>([]);
  isLoading = signal(true);
  loadError = signal('');

  /** Battery level below which the value is highlighted. */
  readonly lowBattery = 20;

  ngOnInit() {
    this.loadData();
  }

  loadData() {
    this.isLoading.set(true);
    this.loadError.set('');
    this.api.getModules(this.selectedSpeciesId).subscribe({
      next: (data) => {
        this.modules.set(data);
        this.isLoading.set(false);
      },
      error: (err) => {
        console.error('Error loading modules:', err);
        this.isLoading.set(false);
        this.loadError.set('Impossible de charger les modules.');
      }
    });
  }

  onSpeciesChange(speciesId: number | null) {
    this.selectedSpeciesId = speciesId;
    this.loadData();
  }

  onModuleClick(module: Module) {
    this.router.navigate(['/modules', module.moduleId]);
  }

  onModuleKeydown(event: KeyboardEvent, module: Module) {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      this.onModuleClick(module);
    }
  }

  /** CSS class of the module icon, derived from its status. */
  statusIconClass(status: string): string {
    return (status ?? '').toLowerCase();
  }

  refreshData() {
    this.loadData();
  }
}
