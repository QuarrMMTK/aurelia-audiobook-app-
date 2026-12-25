import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { AuditLog, RevenueReport, UserProfile, VipGrant, VipPackage } from '../../core/models';

@Component({
  selector: 'app-owner',
  standalone: true,
  imports: [FormsModule, DatePipe, DecimalPipe],
  template: `
    <div class="page-header">
      <div>
        <h1 class="page-title">Owner Console</h1>
        <p class="page-subtitle">Revenue overview, VIP package grants, moderator provisioning, and immutable audit trail.</p>
      </div>
      <button type="button" class="btn btn-secondary btn-sm" (click)="reloadAll()">Refresh</button>
    </div>

    @if (error()) {
      <div class="alert alert-error">{{ error() }}</div>
    }
    @if (message()) {
      <div class="alert alert-success">{{ message() }}</div>
    }

    @if (revenue(); as rev) {
      <div class="grid-stats">
        <div class="card">
          <div class="stat-label">Total Revenue</div>
          <div class="stat-value">\${{ rev.totalRevenueCents / 100 | number: '1.2-2' }}</div>
        </div>
        <div class="card">
          <div class="stat-label">Active VIP Users</div>
          <div class="stat-value">{{ rev.activeVipUsers }}</div>
        </div>
        <div class="card">
          <div class="stat-label">Active Grants</div>
          <div class="stat-value">{{ rev.activeGrants }}</div>
        </div>
        <div class="card">
          <div class="stat-label">Total Grants</div>
          <div class="stat-value">{{ rev.totalGrants }}</div>
        </div>
      </div>
    }

    <div class="tabs">
      <button type="button" class="tab-btn" [class.active]="tab() === 'vip'" (click)="tab.set('vip')">VIP Grants</button>
      <button type="button" class="tab-btn" [class.active]="tab() === 'staff'" (click)="tab.set('staff')">Moderators</button>
      <button type="button" class="tab-btn" [class.active]="tab() === 'audit'" (click)="tab.set('audit')">Audit Logs</button>
    </div>

    @if (tab() === 'vip') {
      <div class="stack">
        <section class="card">
          <h2 class="section-title">Grant VIP Access</h2>
          <form (ngSubmit)="submitGrant()" class="form-grid">
            <div class="field">
              <label>Listener</label>
              <select class="select" name="userId" [(ngModel)]="grantForm.userId" required>
                <option value="">Select user...</option>
                @for (u of users(); track u.id) {
                  <option [value]="u.id">{{ u.displayName }} ({{ u.email }})</option>
                }
              </select>
            </div>
            <div class="field">
              <label>VIP Package</label>
              <select class="select" name="packageId" [(ngModel)]="grantForm.packageId" required>
                <option value="">Select package...</option>
                @for (p of packages(); track p.id) {
                  <option [value]="p.id">{{ p.name }} — {{ p.durationDays }}d (\${{ p.priceCents / 100 | number: '1.2-2' }})</option>
                }
              </select>
            </div>
            <div class="field">
              <label>Note</label>
              <input class="input" name="note" [(ngModel)]="grantForm.note" placeholder="Optional grant note" />
            </div>
            <div class="field" style="justify-content: flex-end;">
              <button type="submit" class="btn btn-primary">Grant VIP</button>
            </div>
          </form>
        </section>

        @if (revenue(); as rev) {
          <section class="card table-wrap">
            <h2 class="section-title">Revenue by Package</h2>
            <table>
              <thead>
                <tr><th>Package</th><th>Grants</th><th>Revenue</th></tr>
              </thead>
              <tbody>
                @for (row of rev.byPackage; track row.packageName) {
                  <tr>
                    <td>{{ row.packageName }}</td>
                    <td>{{ row.grantCount }}</td>
                    <td>\${{ row.revenueCents / 100 | number: '1.2-2' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </section>
        }

        <section class="card table-wrap">
          <h2 class="section-title">Grant History</h2>
          <table>
            <thead>
              <tr><th>User</th><th>Package</th><th>Amount</th><th>Ends</th><th>Status</th><th>Action</th></tr>
            </thead>
            <tbody>
              @for (g of grants(); track g.id) {
                <tr>
                  <td>{{ g.userEmail }}</td>
                  <td>{{ g.packageName }}</td>
                  <td>\${{ g.amountCents / 100 | number: '1.2-2' }}</td>
                  <td>{{ g.endsAt | date: 'mediumDate' }}</td>
                  <td><span class="badge" [class.badge-active]="g.status === 'ACTIVE'" [class.badge-revoked]="g.status === 'REVOKED'" [class.badge-draft]="g.status === 'EXPIRED'">{{ g.status }}</span></td>
                  <td>
                    @if (g.status === 'ACTIVE') {
                      <button type="button" class="btn btn-danger btn-sm" (click)="revoke(g.id)">Revoke</button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </section>
      </div>
    }

    @if (tab() === 'staff') {
      <div class="stack">
        <section class="card">
          <h2 class="section-title">Create Moderator Account</h2>
          <form (ngSubmit)="createModerator()" class="form-grid">
            <div class="field">
              <label>Display Name</label>
              <input class="input" name="modName" [(ngModel)]="modForm.displayName" required placeholder="Alex Moderator" />
            </div>
            <div class="field">
              <label>Email</label>
              <input class="input" type="email" name="modEmail" [(ngModel)]="modForm.email" required placeholder="alex@audiobook.local" />
            </div>
            <div class="field">
              <label>Password (min 8 chars)</label>
              <input class="input" type="password" name="modPassword" [(ngModel)]="modForm.password" required minlength="8" />
            </div>
            <div class="field" style="justify-content: flex-end;">
              <button type="submit" class="btn btn-primary">Create Moderator</button>
            </div>
          </form>
        </section>

        <section class="card table-wrap">
          <h2 class="section-title">Staff &amp; Accounts</h2>
          <table>
            <thead>
              <tr><th>Name</th><th>Email</th><th>Role</th><th>Status</th></tr>
            </thead>
            <tbody>
              @for (u of users(); track u.id) {
                <tr>
                  <td>{{ u.displayName }}</td>
                  <td>{{ u.email }}</td>
                  <td><span class="badge badge-draft">{{ u.role }}</span></td>
                  <td><span class="badge" [class.badge-active]="u.status === 'ACTIVE'" [class.badge-banned]="u.status === 'BANNED'" [class.badge-suspended]="u.status === 'SUSPENDED'">{{ u.status }}</span></td>
                </tr>
              }
            </tbody>
          </table>
        </section>
      </div>
    }

    @if (tab() === 'audit') {
      <section class="card table-wrap">
        <table>
          <thead>
            <tr><th>When</th><th>Actor</th><th>Action</th><th>Entity</th><th>Details</th></tr>
          </thead>
          <tbody>
            @for (log of auditLogs(); track log.id) {
              <tr>
                <td class="muted">{{ log.createdAt | date: 'short' }}</td>
                <td>
                  <div>{{ log.actorEmail }}</div>
                  <div class="muted">{{ log.actorRole }}</div>
                </td>
                <td><span class="badge badge-draft">{{ log.action }}</span></td>
                <td class="muted">{{ log.entityType }}</td>
                <td>{{ log.details }}</td>
              </tr>
            } @empty {
              <tr><td colspan="5" class="muted">No audit logs found.</td></tr>
            }
          </tbody>
        </table>
      </section>
    }
  `,
  styles: [`
    .stack { display: flex; flex-direction: column; gap: 1.25rem; }
    .section-title { margin: 0 0 0.75rem; font-size: 1.05rem; }
    .muted { color: var(--text-muted); font-size: 0.8rem; }
  `]
})
export class OwnerComponent implements OnInit {
  private readonly api = inject(ApiService);

  readonly tab = signal<'vip' | 'staff' | 'audit'>('vip');
  readonly revenue = signal<RevenueReport | null>(null);
  readonly packages = signal<VipPackage[]>([]);
  readonly grants = signal<VipGrant[]>([]);
  readonly users = signal<UserProfile[]>([]);
  readonly auditLogs = signal<AuditLog[]>([]);
  readonly error = signal<string | null>(null);
  readonly message = signal<string | null>(null);

  grantForm = { userId: '', packageId: '', note: '' };
  modForm = { displayName: '', email: '', password: '' };

  async ngOnInit(): Promise<void> {
    await this.reloadAll();
  }

  async reloadAll(): Promise<void> {
    try {
      const [rev, pkgs, grants, users, logs] = await Promise.all([
        this.api.getRevenueReport(),
        this.api.listPackages(),
        this.api.listGrants(),
        this.api.listUsers(),
        this.api.getAuditLogs(0, 50)
      ]);
      this.revenue.set(rev.data);
      this.packages.set(pkgs.data);
      this.grants.set(grants.data);
      this.users.set(users.data.items);
      this.auditLogs.set(logs.data.items);
    } catch (err) {
      this.setErr(err);
    }
  }

  async submitGrant(): Promise<void> {
    if (!this.grantForm.userId || !this.grantForm.packageId) return;
    this.clearAlerts();
    try {
      await this.api.grantVip({
        userId: this.grantForm.userId,
        packageId: this.grantForm.packageId,
        note: this.grantForm.note.trim() || undefined
      });
      this.message.set('VIP access granted.');
      this.grantForm = { userId: '', packageId: '', note: '' };
      await this.reloadAll();
    } catch (err) {
      this.setErr(err);
    }
  }

  async revoke(grantId: string): Promise<void> {
    this.clearAlerts();
    try {
      await this.api.revokeGrant(grantId);
      this.message.set('VIP grant revoked.');
      await this.reloadAll();
    } catch (err) {
      this.setErr(err);
    }
  }

  async createModerator(): Promise<void> {
    this.clearAlerts();
    try {
      await this.api.createModerator({
        displayName: this.modForm.displayName.trim(),
        email: this.modForm.email.trim(),
        password: this.modForm.password
      });
      this.message.set(`Created moderator account ${this.modForm.email}.`);
      this.modForm = { displayName: '', email: '', password: '' };
      await this.reloadAll();
    } catch (err) {
      this.setErr(err);
    }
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
