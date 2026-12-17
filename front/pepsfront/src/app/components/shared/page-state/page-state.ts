/**
 * @author María Paz MUÑOZ ESPEJO
 * @description Shared loading / empty / error block, so every page shows these
 * states the same way.
 *
 * Usage:
 *   <app-page-state kind="loading" />
 *   <app-page-state kind="empty" message="Aucun module à afficher." />
 *   <app-page-state kind="error" [message]="error()" (retry)="loadData()" />
 */
import { Component, computed, input, output } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';

export type PageStateKind = 'loading' | 'empty' | 'error';

const DEFAULT_MESSAGES: Record<PageStateKind, string> = {
  loading: 'Chargement…',
  empty: 'Aucune donnée à afficher.',
  error: 'Impossible de charger les données.',
};

@Component({
  selector: 'app-page-state',
  imports: [MatIconModule, MatButtonModule, MatProgressSpinnerModule],
  template: `
    <div class="page-state" [class]="'page-state page-state-' + kind()"
      [attr.role]="kind() === 'error' ? 'alert' : 'status'">
      @if (kind() === 'loading') {
        <mat-spinner diameter="36" />
      } @else {
        <mat-icon aria-hidden="true">{{ icon() }}</mat-icon>
      }
      <p>{{ text() }}</p>
      @if (kind() === 'error' && retryLabel()) {
        <button mat-stroked-button type="button" (click)="retry.emit()">
          <mat-icon>refresh</mat-icon>
          {{ retryLabel() }}
        </button>
      }
    </div>
  `,
  styles: `
    .page-state {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 12px;
      padding: 48px 24px;
      text-align: center;
      color: var(--text-muted);
    }
    .page-state p { margin: 0; font-size: 15px; }
    .page-state mat-icon { font-size: 44px; width: 44px; height: 44px; opacity: 0.6; }
    .page-state-empty {
      border: 2px dashed var(--border-color);
      border-radius: 12px;
    }
    .page-state-error { color: var(--warn-color); }
    .page-state-error mat-icon { opacity: 0.9; }
  `,
})
export class PageState {
  kind = input.required<PageStateKind>();
  message = input<string | null | undefined>();
  /** Label of the retry button shown with errors; empty string hides it. */
  retryLabel = input('Réessayer');
  retry = output<void>();

  icon = computed(() => (this.kind() === 'error' ? 'error_outline' : 'inbox'));
  text = computed(() => this.message() || DEFAULT_MESSAGES[this.kind()]);
}
