/**
 * CSV export of a species' data over a date range (GET /exports/csv).
 * Available to every authenticated user for the species they supervise
 * (admins: all species). Replaces the former archive page.
 *
 * @author María Paz MUÑOZ ESPEJO
 */
import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { toLocalIso } from '../../models/interfaces';

@Component({
  selector: 'app-exports',
  standalone: true,
  imports: [
    CommonModule, FormsModule, MatCardModule, MatFormFieldModule,
    MatInputModule, MatSelectModule, MatButtonModule, MatIconModule,
  ],
  templateUrl: './exports.html',
  styleUrl: './exports.css',
})
export class Exports {
  private api = inject(ApiService);
  private authService = inject(AuthService);

  readonly speciesOptions = this.authService.supervisedSpecies;

  // Form fields (regular properties for ngModel binding); dates as YYYY-MM-DD
  selectedSpeciesId: number | null = this.speciesOptions()[0]?.speciesId ?? null;
  startDate = this.dateInputValue(-30);
  endDate = this.dateInputValue(0);

  isExporting = signal(false);
  error = signal('');

  private dateInputValue(offsetDays: number): string {
    const d = new Date();
    d.setDate(d.getDate() + offsetDays);
    return toLocalIso(d).slice(0, 10);
  }

  exportCsv() {
    this.error.set('');
    if (this.selectedSpeciesId == null) {
      this.error.set('Sélectionnez une espèce');
      return;
    }
    if (!this.startDate || !this.endDate) {
      this.error.set('Les deux dates sont obligatoires');
      return;
    }
    if (this.endDate < this.startDate) {
      this.error.set('La date de fin doit être postérieure à la date de début');
      return;
    }

    const start = `${this.startDate}T00:00:00`;
    const end = `${this.endDate}T23:59:59`;
    const speciesId = this.selectedSpeciesId;

    this.isExporting.set(true);
    this.api.exportCsv(speciesId, start, end).subscribe({
      next: (blob) => {
        this.isExporting.set(false);
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `peps_report_species_${speciesId}_${this.startDate}_to_${this.endDate}.csv`;
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        URL.revokeObjectURL(url);
      },
      error: (err) => {
        console.error('Error exporting CSV:', err);
        this.isExporting.set(false);
        this.error.set("Erreur lors de l'export");
      },
    });
  }
}
