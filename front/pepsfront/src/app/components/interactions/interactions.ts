/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, Anas EL HOUDI, María Paz MUÑOZ ESPEJO
 * @description Interactions component: lists, filters and exports (CSV) the interactions
 * visible to the current user.
 *
 * Species scoping:
 * - The backend only returns interactions of the user's supervised species (admins see all)
 * - Users with several visible species can narrow the list to one species
 */
import { Component, OnInit, signal, computed, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { Interaction, formatDateTime, toDate } from '../../models/interfaces';
import { MatSelectModule } from '@angular/material/select';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatPaginatorIntl, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { FrenchPaginatorIntl } from '../../paginator-intl';
import { PageState } from '../shared/page-state/page-state';

@Component({
  selector: 'app-interactions',
  imports: [CommonModule, FormsModule, MatCardModule, MatButtonModule, MatIconModule, MatTableModule, MatSelectModule, MatFormFieldModule, MatPaginatorModule, PageState],
  // Provided here rather than in app.config so the paginator stays out of the initial bundle
  providers: [{ provide: MatPaginatorIntl, useClass: FrenchPaginatorIntl }],
  templateUrl: './interactions.html',
  styleUrl: './interactions.css',
})
export class Interactions implements OnInit {
  private api = inject(ApiService);
  private authService = inject(AuthService);

  readonly speciesOptions = this.authService.supervisedSpecies;
  readonly formatDateTime = formatDateTime;

  // Species filter: null = all visible species (regular property for ngModel binding)
  selectedSpeciesId: number | null = null;

  filter = signal('all');
  readonly periods = [
    { value: 'all', label: 'Toutes' },
    { value: 'today', label: "Aujourd'hui" },
    { value: 'yesterday', label: 'Hier' },
    { value: 'week', label: 'Semaine' },
  ];
  interactions = signal<Interaction[]>([]);
  totalElements = signal(0);
  isLoading = signal(true);
  loadError = signal('');
  displayedColumns: string[] = ['date', 'species', 'module', 'sound', 'type'];

  // Table pagination (client side, over the filtered list)
  readonly pageSizeOptions = [25, 50, 100];
  pageIndex = signal(0);
  pageSize = signal(25);

  filteredInteractions = computed(() => {
    const f = this.filter();
    const now = new Date();
    const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    const yesterday = new Date(today);
    yesterday.setDate(yesterday.getDate() - 1);
    const weekAgo = new Date(today);
    weekAgo.setDate(weekAgo.getDate() - 7);

    const all = this.interactions();
    const dateOf = (i: Interaction) => toDate(i.triggeredAt) ?? new Date(0);

    if (f === 'today') {
      return all.filter(i => dateOf(i) >= today);
    }
    if (f === 'yesterday') {
      return all.filter(i => dateOf(i) >= yesterday && dateOf(i) < today);
    }
    if (f === 'week') {
      return all.filter(i => dateOf(i) >= weekAgo);
    }
    return all;
  });

  /** Rows shown on the current table page. */
  pagedInteractions = computed(() => {
    const start = this.pageIndex() * this.pageSize();
    return this.filteredInteractions().slice(start, start + this.pageSize());
  });

  ngOnInit() {
    this.loadData();
  }

  loadData() {
    const sortNewestFirst = (list: Interaction[]) =>
      [...list].sort((a, b) =>
        (toDate(b.triggeredAt)?.getTime() ?? 0) - (toDate(a.triggeredAt)?.getTime() ?? 0));

    const source$ = this.selectedSpeciesId !== null
      ? this.api.getInteractionsBySpecies(this.selectedSpeciesId)
      : this.api.getAllInteractions();

    this.isLoading.set(true);
    this.loadError.set('');
    source$.subscribe({
      next: (data) => {
        this.interactions.set(sortNewestFirst(data));
        this.totalElements.set(data.length);
        this.isLoading.set(false);
      },
      error: (err) => {
        console.error('Error loading interactions:', err);
        this.isLoading.set(false);
        this.loadError.set('Impossible de charger les interactions.');
      }
    });
  }

  onSpeciesChange(speciesId: number | null) {
    this.selectedSpeciesId = speciesId;
    this.pageIndex.set(0);
    this.loadData();
  }

  setFilter(newFilter: string) {
    this.filter.set(newFilter);
    this.pageIndex.set(0);
  }

  onPage(event: PageEvent) {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
  }

  exportAsCsv() {
    const data = this.filteredInteractions();
    if (data.length === 0) return;

    const escape = (value: unknown) => `"${String(value ?? '').replace(/"/g, '""')}"`;
    const headers = ['ID', 'Date', 'Espèce', 'Module', 'Son', 'Type'];
    const rows = data.map(i => [
      i.interactionId,
      escape(formatDateTime(i.triggeredAt)),
      escape(i.speciesName),
      escape(i.moduleName),
      escape(i.soundName),
      escape(i.interactionType),
    ].join(','));

    const csvContent = [headers.join(','), ...rows].join('\n');
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });

    const link = document.createElement('a');
    const url = URL.createObjectURL(blob);
    link.setAttribute('href', url);
    link.setAttribute('download', 'interactions.csv');
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  }
}
