/**
 * Test helper: lightweight AuthService replacement exposing the same read-only signals.
 */
import { computed, signal } from '@angular/core';
import { Species } from '../models/interfaces';

export const SPECIES_FIXTURE: Species[] = [
  { speciesId: 1, name: 'Macaws', description: null },
  { speciesId: 3, name: 'Dolphins', description: null },
];

export function createAuthMock(role = 'ROLE_SOIGNEUR', species: Species[] = SPECIES_FIXTURE, userId = 1) {
  const roleSignal = signal(role);
  return {
    isAuthenticated: signal(true).asReadonly(),
    isInitialized: signal(true).asReadonly(),
    currentUserId: signal<number | null>(userId).asReadonly(),
    currentLogin: signal('test_user').asReadonly(),
    currentRole: roleSignal.asReadonly(),
    supervisedSpecies: signal(species).asReadonly(),
    isAdmin: computed(() => roleSignal() === 'ROLE_ADMIN'),
    canEdit: computed(() => roleSignal() === 'ROLE_ADMIN' || roleSignal() === 'ROLE_SOIGNEUR'),
    login: async () => ({ success: true }),
    logout: () => undefined,
  };
}
