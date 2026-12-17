/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, María Paz MUÑOZ ESPEJO
 * @description Sound upload form (multipart POST /sounds: file, name, soundType, durationSeconds).
 * The duration is read from the file's audio metadata in the browser.
 */
import { Component, inject, signal, output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { ApiService } from '../../../services/api';
import { NewSound } from '../../../models/interfaces';

const ALLOWED_EXTENSIONS = ['mp3', 'wav', 'ogg', 'm4a'];

/** Sound categories used by the seed data; the backend accepts any free-text type. */
export const SOUND_TYPES = ['Vocal', 'Ambiance', 'Naturelle', 'Autre'];

@Component({
  selector: 'app-sound-add',
  standalone: true,
  imports: [
    CommonModule, FormsModule, MatCardModule, MatButtonModule,
    MatIconModule, MatFormFieldModule, MatInputModule, MatSelectModule,
  ],
  templateUrl: './sound-add.html',
  styleUrls: ['./sound-add.css'],
})
export class SoundAddComponent {
  private api = inject(ApiService);

  /** Asks the parent to close the form. */
  cancel = output<void>();
  /** Tells the parent a sound was uploaded so it reloads the list. */
  soundAdded = output<void>();

  readonly soundTypes = SOUND_TYPES;

  newSound = signal<NewSound>({ name: '', soundType: '', durationSeconds: null, file: null });
  isUploading = signal(false);
  uploadError = signal('');

  updateSoundName(name: string) { this.newSound.update(s => ({ ...s, name })); }
  updateSoundType(soundType: string) { this.newSound.update(s => ({ ...s, soundType })); }

  onFileSelected(event: Event) {
    const input = event.target as HTMLInputElement;
    if (!input.files?.length) return;

    const file = input.files[0];
    const extension = file.name.split('.').pop()?.toLowerCase() || '';
    if (!ALLOWED_EXTENSIONS.includes(extension)) {
      this.uploadError.set('Format non supporté (mp3, wav, ogg, m4a)');
      return;
    }
    this.newSound.update(s => ({ ...s, file, durationSeconds: null }));
    this.uploadError.set('');
    this.readDuration(file);
  }

  /** Reads the audio duration from the file metadata (best effort, optional for the backend). */
  private readDuration(file: File) {
    const url = URL.createObjectURL(file);
    const audio = new Audio();
    audio.preload = 'metadata';
    audio.onloadedmetadata = () => {
      if (isFinite(audio.duration)) {
        this.newSound.update(s => ({ ...s, durationSeconds: Math.round(audio.duration) }));
      }
      URL.revokeObjectURL(url);
    };
    audio.onerror = () => URL.revokeObjectURL(url);
    audio.src = url;
  }

  uploadSound() {
    const sound = this.newSound();
    if (!sound.name?.trim()) { this.uploadError.set('Nom obligatoire'); return; }
    if (!sound.soundType?.trim()) { this.uploadError.set('Type obligatoire'); return; }
    if (!sound.file) { this.uploadError.set('Fichier obligatoire'); return; }

    const formData = new FormData();
    formData.append('file', sound.file, sound.file.name);
    formData.append('name', sound.name.trim());
    formData.append('soundType', sound.soundType);
    if (sound.durationSeconds != null) {
      formData.append('durationSeconds', String(sound.durationSeconds));
    }

    this.isUploading.set(true);
    this.api.uploadSound(formData).subscribe({
      next: () => {
        this.isUploading.set(false);
        this.soundAdded.emit();
      },
      error: (err) => {
        this.isUploading.set(false);
        this.uploadError.set(err.error?.message || "Erreur lors de l'envoi");
      },
    });
  }

  onCancel() {
    this.cancel.emit();
  }
}
