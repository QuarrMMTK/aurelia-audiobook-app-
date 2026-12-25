import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { UserRole } from '../core/models';

interface NavLink {
  label: string;
  path: string;
  hint: string;
  roles: UserRole[];
}

const NAV_LINKS: NavLink[] = [
  {
    label: 'Uploader Studio',
    path: '/studio',
    hint: 'Books & bulk chapters',
    roles: ['UPLOADER', 'SUPER_ADMIN']
  },
  {
    label: 'Moderation Desk',
    path: '/moderation',
    hint: 'Queue, reports & users',
    roles: ['MODERATOR', 'SUPER_ADMIN']
  },
  {
    label: 'Owner Console',
    path: '/owner',
    hint: 'VIP, revenue & audit',
    roles: ['SUPER_ADMIN']
  }
];

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="shell">
      <aside class="sidebar">
        <div class="brand">
          <div class="brand-mark">A</div>
          <div>
            <div class="brand-title">Audiobook</div>
            <div class="brand-sub">Admin &amp; Studio</div>
          </div>
        </div>

        <nav class="nav">
          @for (link of visibleLinks(); track link.path) {
            <a [routerLink]="link.path" routerLinkActive="active" class="nav-link">
              <span class="nav-label">{{ link.label }}</span>
              <span class="nav-hint">{{ link.hint }}</span>
            </a>
          }
        </nav>

        <div class="user-box">
          <div class="user-name">{{ auth.user()?.displayName }}</div>
          <div class="user-email">{{ auth.user()?.email }}</div>
          <div class="user-footer">
            <span class="role-pill">{{ auth.role() }}</span>
            <button type="button" class="signout-btn" (click)="auth.logout()">Sign out</button>
          </div>
        </div>
      </aside>

      <main class="content">
        <router-outlet />
      </main>
    </div>
  `,
  styles: [`
    .shell {
      display: grid;
      grid-template-columns: 260px 1fr;
      min-height: 100vh;
    }
    .sidebar {
      background: var(--sidebar-bg);
      color: var(--sidebar-text);
      padding: 1.25rem;
      display: flex;
      flex-direction: column;
      gap: 1.5rem;
      position: sticky;
      top: 0;
      height: 100vh;
      overflow-y: auto;
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 0.75rem;
    }
    .brand-mark {
      width: 38px;
      height: 38px;
      border-radius: 10px;
      background: linear-gradient(135deg, #3b82f6, #d97706);
      color: #ffffff;
      font-weight: 800;
      display: grid;
      place-items: center;
      font-size: 1.15rem;
    }
    .brand-title {
      color: #f8fafc;
      font-weight: 700;
      font-size: 1.05rem;
    }
    .brand-sub {
      color: #94a3b8;
      font-size: 0.75rem;
    }
    .nav {
      display: flex;
      flex-direction: column;
      gap: 0.45rem;
      flex: 1;
    }
    .nav-link {
      display: flex;
      flex-direction: column;
      padding: 0.7rem 0.85rem;
      border-radius: 10px;
      text-decoration: none;
      color: var(--sidebar-text);
      transition: background 120ms ease;
    }
    .nav-link:hover, .nav-link.active {
      background: var(--sidebar-active);
      color: #ffffff;
    }
    .nav-label {
      font-weight: 600;
      font-size: 0.92rem;
    }
    .nav-hint {
      font-size: 0.75rem;
      color: #94a3b8;
    }
    .user-box {
      background: rgba(255, 255, 255, 0.05);
      border-radius: 10px;
      padding: 0.85rem;
      border: 1px solid rgba(255, 255, 255, 0.08);
    }
    .user-name {
      color: #f8fafc;
      font-weight: 600;
      font-size: 0.9rem;
    }
    .user-email {
      color: #94a3b8;
      font-size: 0.76rem;
      word-break: break-all;
      margin-top: 0.1rem;
    }
    .user-footer {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-top: 0.75rem;
      gap: 0.5rem;
    }
    .role-pill {
      font-size: 0.68rem;
      font-weight: 700;
      letter-spacing: 0.04em;
      padding: 0.2rem 0.5rem;
      border-radius: 999px;
      background: rgba(59, 130, 246, 0.2);
      color: #93c5fd;
    }
    .signout-btn {
      background: transparent;
      border: 1px solid rgba(255, 255, 255, 0.18);
      color: #e2e8f0;
      border-radius: 6px;
      padding: 0.28rem 0.55rem;
      font-size: 0.75rem;
      cursor: pointer;
    }
    .signout-btn:hover {
      background: rgba(255, 255, 255, 0.1);
    }
    .content {
      padding: 1.75rem 2rem;
      max-width: 1280px;
      width: 100%;
    }
    @media (max-width: 820px) {
      .shell {
        grid-template-columns: 1fr;
      }
      .sidebar {
        position: static;
        height: auto;
      }
      .content {
        padding: 1rem;
      }
    }
  `]
})
export class ShellComponent {
  readonly auth = inject(AuthService);

  readonly visibleLinks = computed(() => {
    const role = this.auth.role();
    return role ? NAV_LINKS.filter((item) => item.roles.includes(role)) : [];
  });
}
