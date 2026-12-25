import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';
import { roleGuard } from './core/role.guard';
import { ShellComponent } from './layout/shell.component';
import { LoginComponent } from './features/auth/login.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent },
  {
    path: '',
    component: ShellComponent,
    canActivate: [authGuard],
    children: [
      {
        path: 'studio',
        canActivate: [roleGuard(['UPLOADER', 'SUPER_ADMIN'])],
        loadComponent: () => import('./features/studio/studio.component').then((m) => m.StudioComponent)
      },
      {
        path: 'moderation',
        canActivate: [roleGuard(['MODERATOR', 'SUPER_ADMIN'])],
        loadComponent: () => import('./features/moderation/moderation.component').then((m) => m.ModerationComponent)
      },
      {
        path: 'owner',
        canActivate: [roleGuard(['SUPER_ADMIN'])],
        loadComponent: () => import('./features/owner/owner.component').then((m) => m.OwnerComponent)
      },
      { path: '', pathMatch: 'full', redirectTo: 'studio' }
    ]
  },
  { path: '**', redirectTo: '' }
];
