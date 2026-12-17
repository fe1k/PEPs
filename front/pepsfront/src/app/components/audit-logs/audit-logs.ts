import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatTableModule } from '@angular/material/table';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatSelectModule } from '@angular/material/select';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ApiService } from '../../services/api';
import { PageState } from '../shared/page-state/page-state';
import { AuditLog, UserDTO, formatDateTime } from '../../models/interfaces';

const ALL = 'all';

/**
 * Audit log viewer (admin only).
 * Server-side filter by user (GET /audit-logs?userId=), client-side filter by entity type.
 * System events (e.g. failed logins) have no user attached.
 *
 * @author Anas EL HOUDI, María Paz MUÑOZ ESPEJO
 */
@Component({
    selector: 'app-audit-logs',
    standalone: true,
    imports: [
        CommonModule,
        FormsModule,
        MatTableModule,
        MatCardModule,
        MatIconModule,
        MatButtonModule,
        MatSelectModule,
        MatFormFieldModule,
        MatTooltipModule,
        PageState
    ],
    templateUrl: './audit-logs.html',
    styleUrls: ['./audit-logs.css']
})
export class AuditLogsComponent implements OnInit {
    private api = inject(ApiService);

    readonly all = ALL;
    readonly formatDateTime = formatDateTime;

    logs = signal<AuditLog[]>([]);
    users = signal<UserDTO[]>([]);
    loading = signal(false);
    error = signal<string | null>(null);

    // Filters (regular properties for ngModel binding, mirrored in signals)
    selectedUserId: number | typeof ALL = ALL;
    entityFilter = signal<string>(ALL);

    entityTypes = computed(() =>
        [...new Set(this.logs().map(l => l.entityType).filter((t): t is string => !!t))].sort());

    filteredLogs = computed(() => {
        const filter = this.entityFilter();
        const all = this.logs();
        return filter === ALL ? all : all.filter(l => l.entityType === filter);
    });

    displayedColumns = ['action', 'entity', 'userLogin', 'loggedAt', 'details'];

    ngOnInit() {
        this.api.getUsers().subscribe({
            next: (users) => this.users.set([...users].sort((a, b) => a.login.localeCompare(b.login))),
            error: (err) => console.error('[AuditLogs] Error loading users:', err),
        });
        this.loadLogs();
    }

    loadLogs() {
        this.loading.set(true);
        this.error.set(null);

        const userId = this.selectedUserId === ALL ? null : this.selectedUserId;
        this.api.getAuditLogs(userId).subscribe({
            next: (data) => {
                this.logs.set(data);
                this.loading.set(false);
            },
            error: (err) => {
                console.error('[AuditLogs] Error loading logs:', err);
                this.error.set('Erreur lors du chargement des logs');
                this.loading.set(false);
            }
        });
    }

    onUserFilterChange() {
        this.loadLogs();
    }

    onEntityFilterChange(value: string) {
        this.entityFilter.set(value);
    }

    getActionIcon(action: string): string {
        if (action.startsWith('LOGIN') || action === 'LOGOUT') return 'login';
        if (action.startsWith('CREATE') || action === 'UPLOAD' || action.startsWith('RECORD')) return 'add_circle';
        if (action.startsWith('UPDATE') || action.startsWith('ASSIGN') || action.startsWith('ADD')) return 'edit';
        if (action.startsWith('DELETE')) return 'delete';
        if (action.startsWith('EXPORT')) return 'download';
        return 'info';
    }

    /** Badge CSS class (see styles.css) for an audit action. */
    getActionClass(action: string): string {
        if (action.startsWith('DELETE') || action.endsWith('FAILED')) return 'badge-danger';
        if (action.startsWith('CREATE') || action === 'UPLOAD' || action.startsWith('RECORD')) return 'badge-success';
        if (action.startsWith('UPDATE') || action.startsWith('ASSIGN') || action.startsWith('ADD')) return 'badge-warning';
        if (action.startsWith('EXPORT')) return 'badge-info';
        return 'badge-neutral';
    }

    formatEntityInfo(log: AuditLog): string {
        if (!log.entityType) return '—';
        return log.entityId != null ? `${log.entityType} #${log.entityId}` : log.entityType;
    }
}
