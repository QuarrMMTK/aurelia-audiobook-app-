import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService } from './auth.service';
import { UserProfile } from './models';

const makeUser = (role: UserProfile['role']): UserProfile => ({
  id: 'u-1',
  email: 'test@audiobook.local',
  displayName: 'Test User',
  role,
  status: 'ACTIVE',
  vipActive: role === 'PREMIUM_USER' || role === 'SUPER_ADMIN',
  vipExpiresAt: null,
  suspendedUntil: null,
  moderationNote: null,
  createdAt: '2026-12-25T00:00:00Z'
});

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;
  let router: Router;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])]
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('rejects listener accounts on web admin login', async () => {
    const loginPromise = service.login('user@audiobook.local', 'User123!');
    const req = httpMock.expectOne('/api/v1/auth/login');
    req.flush({
      success: true,
      message: 'Signed in',
      data: { accessToken: 'tok-listener', expiresIn: 3600, user: makeUser('USER') },
      timestamp: '2026-12-25T00:00:00Z'
    });

    await expect(loginPromise).rejects.toThrow(/mobile app/i);
    expect(service.isAuthenticated()).toBe(false);
    expect(localStorage.getItem('audiobook_admin_token')).toBeNull();
  });

  it('stores token and user profile for privileged roles', async () => {
    const loginPromise = service.login('studio@audiobook.local', 'Studio123!');
    const req = httpMock.expectOne('/api/v1/auth/login');
    req.flush({
      success: true,
      message: 'Signed in',
      data: { accessToken: 'tok-uploader', expiresIn: 3600, user: makeUser('UPLOADER') },
      timestamp: '2026-12-25T00:00:00Z'
    });

    const user = await loginPromise;
    expect(user.role).toBe('UPLOADER');
    expect(service.isAuthenticated()).toBe(true);
    expect(service.hasAnyRole(['UPLOADER', 'SUPER_ADMIN'])).toBe(true);
    expect(service.hasAnyRole(['SUPER_ADMIN'])).toBe(false);
    expect(localStorage.getItem('audiobook_admin_token')).toBe('tok-uploader');
  });

  it('maps each role to its default landing route', () => {
    expect(service.defaultRouteForRole('SUPER_ADMIN')).toBe('/owner');
    expect(service.defaultRouteForRole('MODERATOR')).toBe('/moderation');
    expect(service.defaultRouteForRole('UPLOADER')).toBe('/studio');
    expect(service.defaultRouteForRole(null)).toBe('/studio');
  });

  it('clears state and redirects to login when refreshMe fails', async () => {
    service.token.set('expired-tok');
    service.user.set(makeUser('MODERATOR'));
    localStorage.setItem('audiobook_admin_token', 'expired-tok');

    const promise = service.refreshMe();
    const req = httpMock.expectOne('/api/v1/auth/me');
    req.flush({ success: false, message: 'Unauthorized', data: null }, { status: 401, statusText: 'Unauthorized' });

    const result = await promise;
    expect(result).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });
});
