/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, Anas EL HOUDI, Santiago Alexander RODRIGUEZ TRIANA, María Paz MUÑOZ ESPEJO
 * @description ApiService: all HTTP calls to the backend controller layer.
 *
 * Data scoping is enforced server-side from the JWT cookie: non-admin users only
 * receive data for their supervised species. The optional speciesId filters narrow
 * the result further (admins may pass any species, other users only their own).
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import {
  AuditLog,
  CreateUserDTO,
  DailyData,
  Interaction,
  Module,
  ModuleConfigUpdate,
  Page,
  Sound,
  StatCard,
  UpdateUserDTO,
  UserDTO,
} from '../models/interfaces';
import { environment } from '../../environments/environment';

@Injectable({
  providedIn: 'root',
})
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = (environment as any).apiUrl || 'http://localhost:8080/PEPs_back';

  /** Sends the HttpOnly jwt cookie with every request. */
  private readonly options = { withCredentials: true };

  /** Builds HttpParams, skipping null/undefined/empty values. */
  private buildParams(values: Record<string, string | number | null | undefined>): HttpParams {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(values)) {
      if (value !== null && value !== undefined && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return params;
  }

  /* ===================== */
  /* Dashboard             */
  /* ===================== */

  /** @param startDate / endDate LocalDateTime ISO strings (YYYY-MM-DDTHH:mm:ss) */
  getDashboardStats(speciesId?: number | null, startDate?: string, endDate?: string): Observable<StatCard> {
    const params = this.buildParams({ speciesId, startDate, endDate });
    return this.http.get<StatCard>(`${this.baseUrl}/dashboard`, { ...this.options, params });
  }

  getDailyStats(speciesId?: number | null, startDate?: string, endDate?: string): Observable<DailyData[]> {
    const params = this.buildParams({ speciesId, startDate, endDate });
    return this.http.get<DailyData[]>(`${this.baseUrl}/daily-stats`, { ...this.options, params });
  }

  /* ===================== */
  /* Interactions          */
  /* ===================== */

  /** Paginated interactions visible to the current user. */
  getInteractions(page = 0, size = 20): Observable<Page<Interaction>> {
    const params = this.buildParams({ page, size });
    return this.http.get<Page<Interaction>>(`${this.baseUrl}/interactions`, { ...this.options, params });
  }

  /**
   * Every interaction visible to the current user, fetched page by page so that
   * nothing is silently cut off when the history grows.
   */
  getAllInteractions(pageSize = 500): Observable<Interaction[]> {
    return this.getInteractions(0, pageSize).pipe(
      switchMap(first => {
        if (first.totalPages <= 1) return of(first.content);
        const rest = Array.from({ length: first.totalPages - 1 }, (_, i) =>
          this.getInteractions(i + 1, pageSize));
        return forkJoin(rest).pipe(
          map(pages => first.content.concat(...pages.map(p => p.content))),
        );
      }),
    );
  }

  getInteractionsBySpecies(speciesId: number): Observable<Interaction[]> {
    return this.http.get<Interaction[]>(`${this.baseUrl}/interactions/species/${speciesId}`, this.options);
  }

  /* ===================== */
  /* IoT modules           */
  /* ===================== */

  getModules(speciesId?: number | null): Observable<Module[]> {
    const params = this.buildParams({ speciesId });
    return this.http.get<Module[]>(`${this.baseUrl}/modules`, { ...this.options, params });
  }

  getModuleById(id: number): Observable<Module> {
    return this.http.get<Module>(`${this.baseUrl}/modules/${id}`, this.options);
  }

  /** Updates volume and playback mode (ROLE_ADMIN / ROLE_SOIGNEUR only). */
  updateModuleConfig(id: number, config: ModuleConfigUpdate): Observable<Module> {
    return this.http.put<Module>(`${this.baseUrl}/modules/${id}/config`, config, this.options);
  }

  /* ===================== */
  /* Sounds                */
  /* ===================== */

  getSounds(soundType?: string | null): Observable<Sound[]> {
    const params = this.buildParams({ type: soundType });
    return this.http.get<Sound[]>(`${this.baseUrl}/sounds`, { ...this.options, params });
  }

  /**
   * Multipart upload. Expected FormData fields: file, name, soundType, durationSeconds (optional).
   * The backend answers 202 Accepted: the sound is stored asynchronously (ready = false until done).
   */
  uploadSound(formData: FormData): Observable<Sound> {
    return this.http.post<Sound>(`${this.baseUrl}/sounds`, formData, this.options);
  }

  deleteSound(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/sounds/${id}`, this.options);
  }

  getSoundFileUrl(id: number): string {
    return `${this.baseUrl}/sounds/${id}/file`;
  }

  /* ===================== */
  /* Users (admin only)    */
  /* ===================== */

  getUsers(): Observable<UserDTO[]> {
    return this.http.get<UserDTO[]>(`${this.baseUrl}/users`, this.options);
  }

  getUserById(id: number): Observable<UserDTO> {
    return this.http.get<UserDTO>(`${this.baseUrl}/users/${id}`, this.options);
  }

  createUser(data: CreateUserDTO): Observable<UserDTO> {
    return this.http.post<UserDTO>(`${this.baseUrl}/users`, data, this.options);
  }

  updateUser(id: number, data: UpdateUserDTO): Observable<UserDTO> {
    return this.http.put<UserDTO>(`${this.baseUrl}/users/${id}`, data, this.options);
  }

  updateUserSpecies(id: number, speciesIds: number[]): Observable<UserDTO> {
    return this.http.put<UserDTO>(`${this.baseUrl}/users/${id}/species`, speciesIds, this.options);
  }

  /** Admin-only password reset (no current password required by the backend). */
  changePassword(userId: number, newPassword: string): Observable<{ message: string }> {
    return this.http.put<{ message: string }>(
      `${this.baseUrl}/users/${userId}/password`,
      { newPassword },
      this.options,
    );
  }

  /* ===================== */
  /* Audit logs (admin)    */
  /* ===================== */

  getAuditLogs(userId?: number | null): Observable<AuditLog[]> {
    const params = this.buildParams({ userId });
    return this.http.get<AuditLog[]>(`${this.baseUrl}/audit-logs`, { ...this.options, params });
  }

  /* ===================== */
  /* CSV export            */
  /* ===================== */

  /** @param start / end LocalDateTime ISO strings (YYYY-MM-DDTHH:mm:ss) */
  exportCsv(speciesId: number, start: string, end: string): Observable<Blob> {
    const params = this.buildParams({ speciesId, start, end });
    return this.http.get(`${this.baseUrl}/exports/csv`, {
      params,
      responseType: 'blob',
      withCredentials: true,
    });
  }
}
