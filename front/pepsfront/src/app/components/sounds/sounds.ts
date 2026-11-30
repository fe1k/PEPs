/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, Anas EL HOUDI, María Paz MUÑOZ ESPEJO
 * @description Sound library: lists, plays, filters by type and deletes sounds.
 * Sounds are shared by every species; admins and caretakers can add/delete them.
 * A freshly uploaded sound has ready = false until the async storage worker finishes.
 */
import { Component, OnInit, signal, computed, inject } from '@angular/core';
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

const ALL_TYPES = 'all';

@Component({
  selector: 'app-sounds',
  standalone: true,
  imports: [
    CommonModule, FormsModule, MatCardModule, MatButtonModule,
    MatIconModule, MatTooltipModule,
    SoundAddComponent,
  ],
  templateUrl: './sounds.html',
  styleUrl: './sounds.css',
})
export class Sounds implements OnInit {
  private api = inject(ApiService);
  private authService = inject(AuthService);
  private audioService = inject(AudioService);

  readonly canEdit = this.authService.canEdit;
  readonly allTypes = ALL_TYPES;

  /** 'list' shows the library, 'add' shows the upload form. */
  viewMode = signal<'list' | 'add'>('list');

  sounds = signal<Sound[]>([]);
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
    this.loadData();
  }

  loadData() {
    this.api.getSounds().subscribe({
      next: (data) => this.sounds.set(data),
      error: (err) => console.error('Error loading sounds:', err),
    });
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
