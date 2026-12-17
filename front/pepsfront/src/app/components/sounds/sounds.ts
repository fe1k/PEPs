/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, Anas EL HOUDI, María Paz MUÑOZ ESPEJO
 * @description Sound library: lists, plays, filters by type and deletes sounds.
 * Sounds are shared by every species; admins and caretakers can add/delete them.
 * A freshly uploaded sound has ready = false until the async storage worker finishes.
 */
import { Component, DestroyRef, OnInit, signal, computed, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ApiService } from '../../services/api';
import { AuthService } from '../../services/auth';
import { AudioService } from '../../services/audio';
import { Sound } from '../../models/interfaces';
import { SoundAddComponent } from './sound-add/sound-add';
import { PageState } from '../shared/page-state/page-state';

const ALL_TYPES = 'all';

/** While a sound is still being processed, the list is refreshed at this interval. */
export const PROCESSING_POLL_MS = 3000;
/** Stop polling after this many refreshes (about 2 minutes) to avoid looping forever. */
export const MAX_PROCESSING_POLLS = 40;

@Component({
  selector: 'app-sounds',
  standalone: true,
  imports: [
    CommonModule, FormsModule, MatCardModule, MatButtonModule,
    MatIconModule, MatTooltipModule,
    SoundAddComponent,
    PageState,
  ],
  templateUrl: './sounds.html',
  styleUrl: './sounds.css',
})
export class Sounds implements OnInit {
  private api = inject(ApiService);
  private authService = inject(AuthService);
  private audioService = inject(AudioService);
  private destroyRef = inject(DestroyRef);

  private pollTimer: ReturnType<typeof setTimeout> | null = null;
  private pollCount = 0;

  readonly canEdit = this.authService.canEdit;
  readonly allTypes = ALL_TYPES;

  /** 'list' shows the library, 'add' shows the upload form. */
  viewMode = signal<'list' | 'add'>('list');

  sounds = signal<Sound[]>([]);
  /** True only for the first load; background refreshes keep the list visible. */
  isLoading = signal(true);
  loadError = signal('');
  soundTypeFilter = signal<string>(ALL_TYPES);
  currentlyPlayingId = this.audioService.currentlyPlayingId;

  /** Distinct sound types present in the library (the backend stores free-text types). */
  soundTypes = computed(() =>
    [...new Set(this.sounds().map(s => s.soundType).filter(Boolean))].sort());

  filteredSounds = computed(() => {
    const filter = this.soundTypeFilter();
    const all = this.sounds();
    return filter === ALL_TYPES ? all : all.filter(s => s.soundType === filter);
  });

  ngOnInit() {
    this.destroyRef.onDestroy(() => this.stopPolling());
    this.loadData();
  }

  loadData() {
    this.pollCount = 0;
    this.loadError.set('');
    this.fetchSounds();
  }

  private fetchSounds() {
    this.stopPolling();
    this.api.getSounds().subscribe({
      next: (data) => {
        this.sounds.set(data);
        this.isLoading.set(false);
        this.pollWhileProcessing();
      },
      error: (err) => {
        console.error('Error loading sounds:', err);
        this.isLoading.set(false);
        this.loadError.set('Impossible de charger les sons.');
      },
    });
  }

  /** Refreshes the list until no sound is still being stored by the async worker. */
  private pollWhileProcessing() {
    const processing = this.sounds().some(s => s.ready === false);
    if (!processing || this.pollCount >= MAX_PROCESSING_POLLS) return;
    this.pollCount++;
    this.pollTimer = setTimeout(() => this.fetchSounds(), PROCESSING_POLL_MS);
  }

  private stopPolling() {
    if (this.pollTimer !== null) {
      clearTimeout(this.pollTimer);
      this.pollTimer = null;
    }
  }

  openAddPage() {
    this.viewMode.set('add');
  }

  closeAddPage(shouldReload: boolean) {
    this.viewMode.set('list');
    if (shouldReload) {
      this.loadData();
    }
  }

  setSoundTypeFilter(filter: string) {
    this.soundTypeFilter.set(filter);
  }

  playSound(sound: Sound) {
    this.audioService.playSound(this.api.getSoundFileUrl(sound.soundId), sound.soundId);
  }

  formatDuration(seconds: number | null): string {
    if (seconds == null) return '—';
    const minutes = Math.floor(seconds / 60);
    return `${minutes}:${String(seconds % 60).padStart(2, '0')}`;
  }

  deleteSound(sound: Sound) {
    if (!confirm(`Supprimer le son "${sound.name}" ?`)) return;
    this.api.deleteSound(sound.soundId).subscribe({
      next: () => this.sounds.update(list => list.filter(s => s.soundId !== sound.soundId)),
      error: (err) => alert(err.error?.message ?? 'Erreur lors de la suppression du son'),
    });
  }
}
