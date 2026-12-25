import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { AudiobookSummary, ContentReport, UserProfile } from '../../core/models';

@Component({
  selector: 'app-moderation',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="page-header">
      <div>
        <h1 class="page-title">Moderation Desk</h1>
        <p class="page-subtitle">Review pending audiobooks, resolve listener reports, and suspend or ban abusive accounts.</p>
      </div>
      <button type="button" class="btn btn-secondary btn-sm" (click)="reloadAll()">Refresh All</button>
    </div>

    @if (error()) {
      <div class="alert alert-error">{{ error() }}</div>
    }
    @if (message()) {
      <div class="alert alert-success">{{ message() }}</div>
    }

    <div class="tabs">
      <button type="button" class="tab-btn" [class.active]="tab() === 'queue'" (click)="tab.set('queue')">
        Review Queue ({{ queue().length }})
      </button>
      <button type="button" class="tab-btn" [class.active]="tab() === 'reports'" (click)="tab.set('reports')">
        Reports ({{ reports().length }})
      </button>
      <button type="button" class="tab-btn" [class.active]="tab() === 'users'" (click)="tab.set('users')">
        Users ({{ users().length }})
      </button>
    </div>

    @if (tab() === 'queue') {
      <section class="card table-wrap">
        <table>
          <thead>
            <tr>
              <th>Book</th>
              <th>Category</th>
              <th>Chapters</th>
              <th>Access</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            @for (book of queue(); track book.id) {
              <tr>
                <td>
                  <strong>{{ book.title }}</strong>
                  <div class="muted">{{ book.author }}</div>
                </td>
                <td>{{ book.category }}</td>
                <td>{{ book.chapterCount }}</td>
                <td>
                  <span class="badge" [class.badge-vip]="book.vipOnly" [class.badge-draft]="!book.vipOnly">
                    {{ book.vipOnly ? 'VIP' : 'FREE' }}
                  </span>
                </td>
                <td>
                  <div class="actions-row">
                    <button type="button" class="btn btn-success btn-sm" (click)="approve(book)">Approve</button>
                    <button type="button" class="btn btn-danger btn-sm" (click)="reject(book)">Reject</button>
                  </div>
                </td>
              </tr>
            } @empty {
              <tr><td colspan="5" class="muted">Review queue is clear.</td></tr>
            }
          </tbody>
        </table>
      </section>
    }

    @if (tab() === 'reports') {
      <section class="card table-wrap">
        <table>
          <thead>
            <tr>
              <th>Audiobook</th>
              <th>Reason</th>
              <th>Reporter</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            @for (r of reports(); track r.id) {
              <tr>
                <td>
                  <strong>{{ r.bookTitle }}</strong>
                  @if (r.details) {
                    <div class="muted">{{ r.details }}</div>
                  }
                </td>
                <td>{{ r.reason }}</td>
                <td class="muted">{{ r.reporterEmail }}</td>
                <td>
                  <span class="badge" [class]="reportBadge(r.status)">{{ r.status }}</span>
                </td>
                <td>
                  @if (r.status === 'OPEN') {
                    <div class="actions-row">
                      <button type="button" class="btn btn-success btn-sm" (click)="resolve(r, 'RESOLVED')">Resolve</button>
                      <button type="button" class="btn btn-secondary btn-sm" (click)="resolve(r, 'DISMISSED')">Dismiss</button>
                    </div>
                  } @else {
                    <span class="muted">{{ r.resolutionNote || 'Closed' }}</span>
                  }
                </td>
              </tr>
            } @empty {
              <tr><td colspan="5" class="muted">No reports filed.</td></tr>
            }
          </tbody>
        </table>
      </section>
    }

    @if (tab() === 'users') {
      <section class="card">
        <div class="actions-row" style="margin-bottom: 1rem;">
          <input class="input" style="max-width: 280px" [(ngModel)]="userSearch" placeholder="Search email or name..." />
          <button type="button" class="btn btn-secondary btn-sm" (click)="loadUsers()">Search</button>
        </div>

        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>User</th>
                <th>Role</th>
                <th>Status</th>
                <th>Note</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              @for (u of users(); track u.id) {
                <tr>
                  <td>
                    <strong>{{ u.displayName }}</strong>
                    <div class="muted">{{ u.email }}</div>
                  </td>
                  <td><span class="badge badge-draft">{{ u.role }}</span></td>
                  <td><span class="badge" [class]="userStatusBadge(u.status)">{{ u.status }}</span></td>
                  <td class="muted">{{ u.moderationNote || '—' }}</td>
                  <td>
                    @if (u.role !== 'SUPER_ADMIN') {
                      <div class="actions-row">
                        @if (u.status === 'ACTIVE') {
                          <button type="button" class="btn btn-secondary btn-sm" (click)="suspend(u)">Suspend 24h</button>
                          <button type="button" class="btn btn-danger btn-sm" (click)="ban(u)">Ban</button>
                        } @else {
                          <button type="button" class="btn btn-success btn-sm" (click)="release(u)">Release</button>
                        }
                      </div>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    }
  `,
  styles: [`
    .muted { color: var(--text-muted); font-size: 0.8rem; }
  `]
})
export class ModerationComponent implements OnInit {
  private readonly api = inject(ApiService);

  readonly tab = signal<'queue' | 'reports' | 'users'>('queue');
  readonly queue = signal<AudiobookSummary[]>([]);
  readonly reports = signal<ContentReport[]>([]);
  readonly users = signal<UserProfile[]>([]);
  readonly error = signal<string | null>(null);
  readonly message = signal<string | null>(null);

  userSearch = '';

  async ngOnInit(): Promise<void> {
    await this.reloadAll();
  }

  async reloadAll(): Promise<void> {
    await Promise.all([this.loadQueue(), this.loadReports(), this.loadUsers()]);
  }

  async loadQueue(): Promise<void> {
    try {
      this.queue.set((await this.api.getReviewQueue()).data);
    } catch (err) {
      this.setErr(err);
    }
  }

  async loadReports(): Promise<void> {
    try {
      this.reports.set((await this.api.listReports()).data);
    } catch (err) {
      this.setErr(err);
    }
  }

  async loadUsers(): Promise<void> {
    try {
      this.users.set((await this.api.listUsers({ q: this.userSearch.trim() || undefined })).data.items);
    } catch (err) {
      this.setErr(err);
    }
  }

  async approve(book: AudiobookSummary): Promise<void> {
    this.clearAlerts();
    try {
      await this.api.approveBook(book.id, 'Approved by moderation');
      this.message.set(`Published "${book.title}".`);
      await this.loadQueue();
    } catch (err) {
      this.setErr(err);
    }
  }

  async reject(book: AudiobookSummary): Promise<void> {
    const reason = prompt(`Rejection reason for "${book.title}":`, 'Audio quality needs improvement');
    if (!reason) return;
    this.clearAlerts();
    try {
      await this.api.rejectBook(book.id, reason);
      this.message.set(`Rejected "${book.title}".`);
      await this.loadQueue();
    } catch (err) {
      this.setErr(err);
    }
  }

  async resolve(report: ContentReport, status: 'RESOLVED' | 'DISMISSED'): Promise<void> {
    const note = prompt(`Note for marking report ${status}:`, status === 'RESOLVED' ? 'Reviewed and addressed' : 'No violation found');
    if (note === null) return;
    this.clearAlerts();
    try {
      await this.api.resolveReport(report.id, status, note);
      this.message.set(`Report marked ${status}.`);
      await this.loadReports();
    } catch (err) {
      this.setErr(err);
    }
  }

  async suspend(user: UserProfile): Promise<void> {
    const reason = prompt(`Reason to suspend ${user.email} for 24h:`, 'Policy review');
    if (!reason) return;
    this.clearAlerts();
    try {
      await this.api.suspendUser(user.id, reason, 24);
      this.message.set(`Suspended ${user.email} for 24 hours.`);
      await this.loadUsers();
    } catch (err) {
      this.setErr(err);
    }
  }

  async ban(user: UserProfile): Promise<void> {
    const reason = prompt(`Reason to permanently ban ${user.email}:`, 'Repeated policy violations');
    if (!reason) return;
    this.clearAlerts();
    try {
      await this.api.banUser(user.id, reason);
      this.message.set(`Banned ${user.email}.`);
      await this.loadUsers();
    } catch (err) {
      this.setErr(err);
    }
  }

  async release(user: UserProfile): Promise<void> {
    this.clearAlerts();
    try {
      await this.api.releaseUser(user.id, 'Released by moderator');
      this.message.set(`Released ${user.email} back to ACTIVE.`);
      await this.loadUsers();
    } catch (err) {
      this.setErr(err);
    }
  }

  reportBadge(status: string): string {
    if (status === 'OPEN') return 'badge-open';
    if (status === 'RESOLVED') return 'badge-resolved';
    return 'badge-dismissed';
  }

  userStatusBadge(status: string): string {
    if (status === 'ACTIVE') return 'badge-active';
    if (status === 'SUSPENDED') return 'badge-suspended';
    return 'badge-banned';
  }

  private clearAlerts(): void {
    this.error.set(null);
    this.message.set(null);
  }

  private setErr(err: unknown): void {
    const msg = (err as { error?: { message?: string }; message?: string })?.error?.message
      ?? (err as { message?: string })?.message
      ?? 'Request failed';
    this.error.set(msg);
  }
}
