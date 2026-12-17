/**
 * @author María Paz MUÑOZ ESPEJO
 * @description Home page for phones: a greeting, a warning when modules need attention,
 * one card per species (modules online and today's interactions) and quick links.
 *
 * Data comes from existing endpoints: GET /modules and GET /dashboard per species
 * (bounded to today). The backend already limits both to the user's species.
 */
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin, of, catchError, map } from 'rxjs';
import { MatIconModule } from '@angular/material/icon';
import { MatRippleModule } from '@angular/material/core';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { Module, toLocalIso } from '../../models/interfaces';
import { PageState } from '../shared/page-state/page-state';

export interface SpeciesSummary {
  speciesId: number;
  name: string;
  modulesOnline: number;
  modulesTotal: number;
  /** null when today's count could not be loaded. */
  interactionsToday: number | null;
}

interface QuickLink {
  path: string;
  label: string;
  icon: string;
}

const QUICK_LINKS: QuickLink[] = [
  { path: '/modules', label: 'Modules', icon: 'developer_board' },
  { path: '/sounds', label: 'Sons', icon: 'music_note' },
  { path: '/interactions', label: 'Interactions', icon: 'history' },
  { path: '/exports', label: 'Export', icon: 'download' },
];

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [RouterLink, MatIconModule, MatRippleModule, PageState],
  templateUrl: './home.html',
  styleUrls: ['./home.css'],
})
export class Home implements OnInit {
  private api = inject(ApiService);
  private auth = inject(AuthService);

  readonly lowBattery = 20;
  readonly quickLinks = QUICK_LINKS;

  readonly login = this.auth.currentLogin;
  readonly today = new Date().toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' });

  modules = signal<Module[]>([]);
  species = signal<SpeciesSummary[]>([]);
  isLoading = signal(true);
  loadError = signal('');

  /** Modules that are offline or in error. */
  offlineCount = computed(() => this.modules().filter(m => m.status !== 'ONLINE').length);
  lowBatteryCount = computed(() =>
    this.modules().filter(m => m.batteryLevel != null && m.batteryLevel < this.lowBattery).length);
  needsAttention = computed(() => this.offlineCount() > 0 || this.lowBatteryCount() > 0);

  ngOnInit() {
    this.loadData();
  }

  loadData() {
    this.isLoading.set(true);
    this.loadError.set('');

    this.api.getModules().subscribe({
      next: modules => {
        this.modules.set(modules);
        this.loadSpecies(modules);
      },
      error: err => {
        console.error('Error loading modules:', err);
        this.isLoading.set(false);
        this.loadError.set('Impossible de charger vos espèces.');
      },
    });
  }

  /** Builds one summary per species, then fetches today's interaction count for each. */
  private loadSpecies(modules: Module[]) {
    const summaries = this.groupBySpecies(modules);
    if (summaries.length === 0) {
      this.species.set([]);
      this.isLoading.set(false);
      return;
    }

    const start = new Date();
    start.setHours(0, 0, 0, 0);
    const end = new Date();
    end.setHours(23, 59, 59, 0);

    const counts = summaries.map(s =>
      this.api.getDashboardStats(s.speciesId, toLocalIso(start), toLocalIso(end)).pipe(
        map(stats => stats.totalInteractions),
        catchError(() => of(null)),
      ));

    forkJoin(counts).subscribe(values => {
      this.species.set(summaries.map((s, i) => ({ ...s, interactionsToday: values[i] })));
      this.isLoading.set(false);
    });
  }

  private groupBySpecies(modules: Module[]): SpeciesSummary[] {
    const byId = new Map<number, SpeciesSummary>();
    const entry = (id: number, name: string) => {
      if (!byId.has(id)) {
        byId.set(id, { speciesId: id, name, modulesOnline: 0, modulesTotal: 0, interactionsToday: null });
      }
      return byId.get(id)!;
    };

    // Supervised species are listed even when they have no module yet.
    for (const s of this.auth.supervisedSpecies()) {
      entry(s.speciesId, s.name);
    }
    for (const m of modules) {
      if (m.speciesId == null) continue;
      const summary = entry(m.speciesId, m.speciesName ?? `Espèce ${m.speciesId}`);
      summary.modulesTotal++;
      if (m.status === 'ONLINE') summary.modulesOnline++;
    }
    return [...byId.values()].sort((a, b) => a.name.localeCompare(b.name, 'fr'));
  }

  plural(count: number, word: string): string {
    return `${count} ${word}${count > 1 ? 's' : ''}`;
  }
}
