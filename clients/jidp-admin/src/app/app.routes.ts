import { Routes } from '@angular/router';
import { AdminPage } from './admin-page/admin-page';
import { loginGuard } from './shared/login.guard';

export const routes: Routes = [
  { path: '', component: AdminPage, canActivate: [loginGuard] },
  { path: '**', redirectTo: '' },
];
