import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { authGuard } from './auth.guard';
import { roleGuard } from './role.guard';
import { jwtInterceptor } from './jwt.interceptor';
import { AuthService } from './auth.service';

describe('Guards and JWT Interceptor', () => {
  let auth: AuthService;
  let router: Router;
  let http: HttpClient;
  let httpMock: HttpTestingController;

  const dummyRoute = {} as ActivatedRouteSnapshot;
  const dummyState = { url: '/studio' } as RouterStateSnapshot;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([jwtInterceptor])),
        provideHttpClientTesting()
      ]
    });
    auth = TestBed.inject(AuthService);
    router = TestBed.inject(Router);
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('authGuard redirects unauthenticated users to /login', () => {
    const res = TestBed.runInInjectionContext(() => authGuard(dummyRoute, dummyState));
    expect(res instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(res as UrlTree)).toBe('/login');
  });

  it('roleGuard allows matching roles and redirects mismatched roles', () => {
    auth.token.set('tok');
    auth.user.set({
      id: '1', email: 'mod@local', displayName: 'Mod', role: 'MODERATOR',
      status: 'ACTIVE', vipActive: true, vipExpiresAt: null, suspendedUntil: null,
      moderationNote: null, createdAt: '2026-12-25T00:00:00Z'
    });

    const allowMod = TestBed.runInInjectionContext(() => roleGuard(['MODERATOR', 'SUPER_ADMIN'])(dummyRoute, dummyState));
    expect(allowMod).toBe(true);

    const denyOwner = TestBed.runInInjectionContext(() => roleGuard(['SUPER_ADMIN'])(dummyRoute, dummyState));
    expect(denyOwner instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(denyOwner as UrlTree)).toBe('/moderation');
  });

  it('jwtInterceptor attaches Bearer token only to /api/ URLs', () => {
    auth.token.set('secret-jwt');

    http.get('/api/v1/studio/books').subscribe();
    const apiReq = httpMock.expectOne('/api/v1/studio/books');
    expect(apiReq.request.headers.get('Authorization')).toBe('Bearer secret-jwt');
    apiReq.flush({});

    http.get('https://external.example.com/presigned-put').subscribe();
    const extReq = httpMock.expectOne('https://external.example.com/presigned-put');
    expect(extReq.request.headers.has('Authorization')).toBe(false);
    extReq.flush({});
  });
});
