import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="login-page">
      <div class="login-card">
        <div class="brand-row">
          <div class="mark">A</div>
          <div>
            <h1>Audiobook Console</h1>
            <p>Uploader Studio · Moderation · Super Admin</p>
          </div>
        </div>

        @if (error()) {
          <div class="alert alert-error">{{ error() }}</div>
        }

        <form (ngSubmit)="submit()" class="login-form">
          <div class="field">
            <label for="email">Email</label>
            <input
              id="email"
              name="email"
              type="email"
              class="input"
              required
              [(ngModel)]="email"
              placeholder="studio@audiobook.local"
            />
          </div>

          <div class="field">
            <label for="password">Password</label>
            <input
              id="password"
              name="password"
              type="password"
              class="input"
              required
              [(ngModel)]="password"
              placeholder="Enter password"
            />
          </div>

          <button type="submit" class="btn btn-primary" [disabled]="loading()">
            {{ loading() ? 'Signing in...' : 'Sign in' }}
          </button>
        </form>

        <div class="demo-section">
          <div class="demo-label">Local Dev Demo Accounts (fill form)</div>
          <div class="demo-grid">
            <button type="button" class="btn btn-secondary btn-sm" (click)="fillDemo('studio@audiobook.local', 'Studio123!')">
              Uploader
            </button>
            <button type="button" class="btn btn-secondary btn-sm" (click)="fillDemo('mod@audiobook.local', 'Mod123!')">
              Moderator
            </button>
            <button type="button" class="btn btn-secondary btn-sm" (click)="fillDemo('admin@audiobook.local', 'Admin123!')">
              Super Admin
            </button>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .login-page {
      min-height: 100vh;
      display: grid;
      place-items: center;
      background: radial-gradient(circle at top left, #1e293b, #0f172a 60%);
      padding: 1.5rem;
    }
    .login-card {
      width: 100%;
      max-width: 420px;
      background: #ffffff;
      border-radius: 16px;
      padding: 2rem;
      box-shadow: 0 24px 48px rgba(0, 0, 0, 0.25);
    }
    .brand-row {
      display: flex;
      align-items: center;
      gap: 0.9rem;
      margin-bottom: 1.5rem;
    }
    .mark {
      width: 44px;
      height: 44px;
      border-radius: 12px;
      background: linear-gradient(135deg, #2563eb, #d97706);
      color: #ffffff;
      display: grid;
      place-items: center;
      font-weight: 800;
      font-size: 1.25rem;
    }
    h1 {
      margin: 0;
      font-size: 1.25rem;
    }
    p {
      margin: 0.15rem 0 0;
      font-size: 0.82rem;
      color: var(--text-muted);
    }
    .login-form {
      display: flex;
      flex-direction: column;
      gap: 1rem;
    }
    .demo-section {
      margin-top: 1.5rem;
      padding-top: 1.1rem;
      border-top: 1px solid var(--border);
    }
    .demo-label {
      font-size: 0.74rem;
      color: var(--text-muted);
      font-weight: 600;
      margin-bottom: 0.6rem;
    }
    .demo-grid {
      display: grid;
      grid-template-columns: repeat(3, 1fr);
      gap: 0.5rem;
    }
  `]
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  email = '';
  password = '';
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  fillDemo(email: string, password: string): void {
    this.email = email;
    this.password = password;
    this.error.set(null);
  }

  async submit(): Promise<void> {
    this.error.set(null);
    this.loading.set(true);
    try {
      const user = await this.auth.login(this.email.trim(), this.password);
      await this.router.navigate([this.auth.defaultRouteForRole(user.role)]);
    } catch (err: unknown) {
      const msg = (err as { error?: { message?: string }; message?: string })?.error?.message
        ?? (err as { message?: string })?.message
        ?? 'Sign in failed';
      this.error.set(msg);
    } finally {
      this.loading.set(false);
    }
  }
}
