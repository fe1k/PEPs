/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, Anas EL HOUDI, María Paz MUÑOZ ESPEJO
 * @description TypeScript interfaces mirroring the backend DTOs (peps.peps_back.dto).
 *
 * Access model (controller layer):
 * - Roles: ROLE_ADMIN, ROLE_SOIGNEUR (caretaker, read/write), ROLE_CHERCHEUR (researcher, read-only)
 * - Non-admin users only see data for their supervised species.
 */

/** LocalDateTime as serialized by Jackson: ISO string or [y, m, d, h, min, s?, nanos?] array. */
export type ApiDateTime = string | number[] | null;

export type Role = 'ROLE_ADMIN' | 'ROLE_SOIGNEUR' | 'ROLE_CHERCHEUR';

export const ROLE_LABELS: Partial<Record<string, string>> = {
  ROLE_ADMIN: 'Administrateur',
  ROLE_SOIGNEUR: 'Soigneur',
  ROLE_CHERCHEUR: 'Chercheur',
};

/* ===================== */
/* Auth & species        */
/* ===================== */

export interface Species {
  speciesId: number;
  name: string;
  description: string | null;
}

export interface AuthResponse {
  authenticated: boolean;
  userId: number;
  login: string;
  role: Role | string;
  supervisedSpecies: Species[];
  message: string;
}

/* ===================== */
/* Dashboard             */
/* ===================== */

export interface StatCard {
  totalInteractions: number;
  activeModules: number;
  lastInteraction: string;
}

export interface DailyData {
  time: string;
  count: number;
}

/* ===================== */
/* Interactions          */
/* ===================== */

export interface Interaction {
  interactionId: number;
  interactionType: string;
  triggeredAt: ApiDateTime;
  moduleId: number | null;
  moduleName: string | null;
  speciesId: number | null;
  speciesName: string | null;
  soundId: number | null;
  soundName: string | null;
}

/** Spring Data Page<T> as serialized by Jackson. */
export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

/* ===================== */
/* IoT modules           */
/* ===================== */

export type ModuleStatus = 'ONLINE' | 'OFFLINE' | 'ERROR';
export type ModuleMode = 'MANUAL' | 'RANDOM' | 'PROGRAMMED' | 'SEQUENTIAL';

export const MODULE_MODES: ModuleMode[] = ['MANUAL', 'RANDOM', 'PROGRAMMED', 'SEQUENTIAL'];

export const MODULE_MODE_LABELS: Partial<Record<string, string>> = {
  MANUAL: 'Manuel',
  RANDOM: 'Aléatoire',
  PROGRAMMED: 'Programmé',
  SEQUENTIAL: 'Séquentiel',
};

export const MODULE_STATUS_LABELS: Partial<Record<string, string>> = {
  ONLINE: 'En ligne',
  OFFLINE: 'Hors ligne',
  ERROR: 'Erreur',
};

/** Badge CSS class (see styles.css) for a module status. */
export function moduleStatusBadge(status: string | null | undefined): string {
  switch (status) {
    case 'ONLINE': return 'badge-success';
    case 'OFFLINE': return 'badge-warning';
    case 'ERROR': return 'badge-danger';
    default: return 'badge-neutral';
  }
}

export interface Module {
  moduleId: number;
  name: string;
  ipAddress: string | null;
  status: ModuleStatus | string;
  batteryLevel: number | null;
  volume: number | null;
  currentMode: ModuleMode | string | null;
  isActive: boolean | null;
  lastSeenAt: ApiDateTime;
  speciesId: number | null;
  speciesName: string | null;
  playlistId: number | null;
  playlistName: string | null;
}

export interface ModuleConfigUpdate {
  volume: number;
  currentMode: ModuleMode | string;
}

/* ===================== */
/* Sounds                */
/* ===================== */

export interface Sound {
  soundId: number;
  name: string;
  soundType: string;
  extension: string;
  durationSeconds: number | null;
  /** false while the async storage worker has not finished uploading to MinIO. */
  ready: boolean | null;
  createdAt: ApiDateTime;
}

export interface NewSound {
  name: string;
  soundType: string;
  durationSeconds: number | null;
  file: File | null;
}

/* ===================== */
/* Users                 */
/* ===================== */

export interface UserDTO {
  userId: number;
  login: string;
  role: Role | string;
  isActive: boolean | null;
  createdAt: ApiDateTime;
  updatedAt: ApiDateTime;
  supervisedSpecies: Species[];
}

export interface CreateUserDTO {
  login: string;
  password: string;
  role: Role | string;
  isActive: boolean;
  speciesIds: number[];
}

export interface UpdateUserDTO {
  login?: string;
  role?: Role | string;
  isActive?: boolean;
  speciesIds?: number[];
}

/* ===================== */
/* Audit logs            */
/* ===================== */

export interface AuditLog {
  logId: number;
  action: string;
  entityType: string | null;
  entityId: number | null;
  details: string | null;
  loggedAt: ApiDateTime;
  userId: number | null;
  userLogin: string | null;
}

/* ===================== */
/* Helpers               */
/* ===================== */

/** Converts a Jackson LocalDateTime (ISO string or array) to a JS Date. */
export function toDate(value: ApiDateTime | undefined): Date | null {
  if (value == null) return null;
  if (Array.isArray(value)) {
    const [y, m, d, h = 0, min = 0, s = 0] = value;
    return new Date(y, m - 1, d, h, min, s);
  }
  const date = new Date(value);
  return isNaN(date.getTime()) ? null : date;
}

/** Formats a Jackson LocalDateTime as "YYYY-MM-DD HH:mm:ss" (local time), or '—'. */
export function formatDateTime(value: ApiDateTime | undefined): string {
  const d = toDate(value);
  if (!d) return '—';
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} `
    + `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`;
}

/** Formats a JS Date as a LocalDateTime ISO string ("YYYY-MM-DDTHH:mm:ss") for @DateTimeFormat(ISO.DATE_TIME). */
export function toLocalIso(d: Date): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T`
    + `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`;
}
