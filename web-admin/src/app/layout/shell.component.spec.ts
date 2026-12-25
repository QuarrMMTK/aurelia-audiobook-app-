import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { ShellComponent } from './shell.component';
import { AuthService } from '../core/auth.service';
import { UserRole } from '../core/models';

describe('ShellComponent role-based sidebar', () => {
  const setupWithRole = (role: UserRole) => {
    localStorage.clear();
    TestBed.configureTestingModule({
      imports: [ShellComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    });
    const auth = TestBed.inject(AuthService);
    auth.token.set('tok');
    auth.user.set({
      id: '1', email: `${role.toLowerCase()}@audiobook.local`, displayName: role,
      role, status: 'ACTIVE', vipActive: true, vipExpiresAt: null,
      suspendedUntil: null, moderationNote: null, createdAt: '2026-12-25T00:00:00Z'
    });
    const fixture = TestBed.createComponent(ShellComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  it('shows only Uploader Studio for UPLOADER', () => {
    const el = setupWithRole('UPLOADER');
    const labels = Array.from(el.querySelectorAll('.nav-label')).map((n) => n.textContent?.trim());
    expect(labels).toEqual(['Uploader Studio']);
  });

  it('shows only Moderation Desk for MODERATOR', () => {
    const el = setupWithRole('MODERATOR');
    const labels = Array.from(el.querySelectorAll('.nav-label')).map((n) => n.textContent?.trim());
    expect(labels).toEqual(['Moderation Desk']);
  });

  it('shows all three workspaces for SUPER_ADMIN', () => {
    const el = setupWithRole('SUPER_ADMIN');
    const labels = Array.from(el.querySelectorAll('.nav-label')).map((n) => n.textContent?.trim());
    expect(labels).toEqual(['Uploader Studio', 'Moderation Desk', 'Owner Console']);
  });
});
