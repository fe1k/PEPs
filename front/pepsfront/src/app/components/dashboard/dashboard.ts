/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, Anas EL HOUDI
 * @description This file contains the logic for the dashboard component, which displays statistics and daily data.
 * 
 * Species scoping:
 * - Users supervising several species (and admins, who see all of them) can filter by species
 * - The backend restricts results to the user's supervised species
 */
import { Component, OnInit, computed, signal, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { StatCard, DailyData, toLocalIso } from '../../models/interfaces';
import { FormsModule } from '@angular/forms';
import { MatSelectModule } from '@angular/material/select';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatButtonModule } from '@angular/material/button';
import { PageState } from '../shared/page-state/page-state';

@Component({
  selector: 'app-dashboard',
  imports: [CommonModule, MatCardModule, MatIconModule, MatTooltipModule, FormsModule, MatSelectModule, MatFormFieldModule, MatButtonModule, PageState],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css',
})
export class Dashboard implements OnInit {
  private readonly api = inject(ApiService);
  private readonly authService = inject(AuthService);

  /** Species the user can see (admins receive every species). */
  readonly speciesOptions = this.authService.supervisedSpecies;

  // Species filter: null = all visible species (regular property for ngModel binding)
  selectedSpeciesId: number | null = null;

  stats = signal<StatCard>({
    totalInteractions: 0,
    activeModules: 0,
    lastInteraction: ''
  });
  statsLoading = signal(true);
  chartLoading = signal(true);
  loadError = signal('');

  dailyChartData = signal<DailyData[]>([]);

  /** Highest count of the period: bars are scaled against it so they never overflow. */
  maxCount = computed(() => Math.max(0, ...this.dailyChartData().map(d => d.count)));

  /** Y-axis labels, top to bottom: the maximum, its half and zero. */
  yTicks = computed(() => {
    const max = this.maxCount();
    return max === 0 ? [] : [max, Math.round(max / 2), 0];
  });

  /** False when the period has no interaction at all: the chart shows an empty state instead. */
  hasChartData = computed(() => this.maxCount() > 0);

  // Date Filter
  selectedPeriod = 'today';

  // Pagination State
  visibleWeekIndex = 0;

  periods = [
    { value: 'today', label: "Aujourd'hui" },
    { value: 'yesterday', label: 'Hier' },
    { value: 'week', label: '7 derniers jours' },
    { value: 'month', label: '30 derniers jours' }
  ];

  interactionLabel = 'Interactions du jour';
  chartLabel = 'Utilisations du jour';

  ngOnInit() {
    this.loadData();
  }

  getPeriodDates(): { start: string, end: string } {
    const end = new Date();
    const start = new Date();

    // Set end of today for consistent range (optional, but good for "inclusive" ranges)
    end.setHours(23, 59, 59, 999);

    switch (this.selectedPeriod) {
      case 'today':
        start.setHours(0, 0, 0, 0);
        break;
      case 'yesterday':
        start.setDate(start.getDate() - 1);
        start.setHours(0, 0, 0, 0);

        // precise end of yesterday
        end.setDate(end.getDate() - 1);
        end.setHours(23, 59, 59, 999);
        break;
      case 'week':
        // 7 days including today
        start.setDate(start.getDate() - 6);
        start.setHours(0, 0, 0, 0);
        break;
      case 'month':
        // 30 days including today
        start.setDate(start.getDate() - 29);
        start.setHours(0, 0, 0, 0);
        break;
    }

    return {
      start: toLocalIso(start),
      end: toLocalIso(end)
    };
  }

  updateLabels() {
    switch (this.selectedPeriod) {
      case 'today':
        this.interactionLabel = 'Interactions du jour';
        this.chartLabel = 'Utilisations du jour';
        break;
      case 'yesterday':
        this.interactionLabel = "Interactions d'hier";
        this.chartLabel = "Utilisations d'hier";
        break;
      case 'week':
        this.interactionLabel = 'Interactions (7 derniers jours)';
        this.chartLabel = 'Utilisations (7 derniers jours)';
        break;
      case 'month':
        this.interactionLabel = 'Interactions (30 derniers jours)';
        this.chartLabel = 'Utilisations (30 derniers jours)';
        break;
    }
  }

  loadData() {
    const speciesId = this.selectedSpeciesId;
    const { start, end } = this.getPeriodDates();

    this.updateLabels();

    this.statsLoading.set(true);
    this.chartLoading.set(true);
    this.loadError.set('');

    this.api.getDashboardStats(speciesId, start, end).subscribe({
      next: (data) => {
        this.stats.set(data);
        this.statsLoading.set(false);
      },
      error: (err) => {
        console.error('Error loading dashboard:', err);
        this.statsLoading.set(false);
        this.loadError.set('Impossible de charger les statistiques.');
      }
    });

    this.api.getDailyStats(speciesId, start, end).subscribe({
      next: (data) => {
        this.dailyChartData.set(data);
        this.visibleWeekIndex = 0;
        this.chartLoading.set(false);
      },
      error: (err) => {
        console.error('Error loading daily stats:', err);
        this.chartLoading.set(false);
        this.loadError.set('Impossible de charger les statistiques.');
      }
    });
  }

  onSpeciesChange(speciesId: number | null) {
    this.selectedSpeciesId = speciesId;
    this.loadData();
  }

  /** Bar height in % of the chart area; a non-zero count always stays visible. */
  barHeight(count: number): number {
    const max = this.maxCount();
    if (max === 0 || count <= 0) return 0;
    return Math.max(2, (count / max) * 100);
  }

  formatLabel(time: string): string {
    // time is either "8h", "10h" (from hourly) OR "2023-10-25" (from daily)

    if (this.selectedPeriod === 'today' || this.selectedPeriod === 'yesterday') {
      return time; // Already formatted as "8h" by backend
    }

    // specific handling for daily dates YYYY-MM-DD
    const date = new Date(time);
    if (!isNaN(date.getTime())) {
      // Return DD/MM
      const day = date.getDate().toString().padStart(2, '0');
      const month = (date.getMonth() + 1).toString().padStart(2, '0');
      return `${day}/${month}`;
    }

    return time;
  }

  // --- Pagination Logic ---

  // Helper to determine page size based on period
  get pageSize(): number {
    if (this.selectedPeriod === 'today' || this.selectedPeriod === 'yesterday') return 8;
    return 7;
  }

  get paginatedChartData(): DailyData[] {
    const data = this.dailyChartData();

    if (this.selectedPeriod === 'week') {
      return data;
    }

    // For today/yesterday, we only paginate if data.length > 8
    if ((this.selectedPeriod === 'today' || this.selectedPeriod === 'yesterday') && data.length <= 8) {
      return data;
    }

    const pageSize = this.pageSize;
    const totalItems = data.length;

    // Calculate start/end indices from the back (since we want "most recent" first)
    // Page 0 => [total - pageSize, total]

    let endIdx = totalItems - (this.visibleWeekIndex * pageSize);
    let startIdx = endIdx - pageSize;

    // Clamp
    if (endIdx > totalItems) endIdx = totalItems;
    if (endIdx < 0) endIdx = 0;

    if (startIdx < 0) startIdx = 0;

    return data.slice(startIdx, endIdx);
  }

  hasPreviousPage(): boolean {
    if (this.selectedPeriod === 'week') return false;

    const data = this.dailyChartData();
    const pageSize = this.pageSize;

    // If today/yesterday and small dataset, no pagination
    if ((this.selectedPeriod === 'today' || this.selectedPeriod === 'yesterday') && data.length <= 8) return false;

    const totalItems = data.length;
    return ((this.visibleWeekIndex + 1) * pageSize) < totalItems;
  }

  hasNextPage(): boolean {
    if (this.selectedPeriod === 'week') return false;

    const data = this.dailyChartData();
    if ((this.selectedPeriod === 'today' || this.selectedPeriod === 'yesterday') && data.length <= 8) return false;

    return this.visibleWeekIndex > 0;
  }

  previousPage() {
    if (this.hasPreviousPage()) {
      this.visibleWeekIndex++;
    }
  }

  nextPage() {
    if (this.hasNextPage()) {
      this.visibleWeekIndex--;
    }
  }

  getRangeLabel(): string {
    // If 'week', we show full range.
    // If 'month', 'today', 'yesterday' we show range of *visible* data (paginated or not).

    const currentData = this.selectedPeriod === 'week' ? this.dailyChartData() : this.paginatedChartData;

    if (!currentData || currentData.length === 0) return '';

    const start = this.formatLabel(currentData[0].time);
    const end = this.formatLabel(currentData[currentData.length - 1].time);

    // For hourly views (today/yesterday), we might want a separator like " - " instead of "Du ... au ..."
    // Check if labels contains "/" (date) or "h" (hour)
    if (start.includes('h')) {
      return `${start} - ${end}`;
    }

    return `Du ${start} au ${end}`;
  }

  onPeriodChange(period: string) {
    this.selectedPeriod = period;
    this.loadData();
  }
}
