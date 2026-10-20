import { Routes } from '@angular/router';
import { MainLayoutComponent } from './layout/main-layout.component';
import { authGuard, guestGuard, homeGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';

export const routes: Routes = [
  {
    path: '',
    component: MainLayoutComponent,
    canActivate: [authGuard],
    children: [
      // P3.5 : accueil dépendant du rôle (biblio → /dashboard, user → /books).
      { path: '', pathMatch: 'full', canActivate: [homeGuard], children: [] },
      {
        path: 'dashboard',
        canActivate: [roleGuard],
        data: { roles: ['BIBLIOTHECAIRE'] },
        loadComponent: () => import('./features/bibliothecaire/dashboard/dashboard').then(m => m.DashboardPage)
      },
      {
        path: 'books',
        loadComponent: () => import('./features/books/books-list/books-list').then(m => m.BooksListPage)
      },
      {
        // P3.4 : « mes emprunts » réservé aux utilisateurs authentifiés.
        // Tous les rôles y ont accès (chacun ne voit que ses emprunts) ;
        // `authGuard` est répété ici pour rendre la protection explicite
        // au niveau de la route, en plus de celle du layout parent.
        path: 'loans',
        canActivate: [authGuard],
        loadComponent: () => import('./features/loans/pages/my-loans.page').then(m => m.MyLoansPage)
      },
      {
        path: 'loans/manage',
        canActivate: [roleGuard],                  
        data: { roles: ['BIBLIOTHECAIRE'] },           
        loadComponent: () => import('./features/loans/pages/manage-loans.page').then(m => m.ManageLoansPage)
      },
      {
        path: 'reservations',
        loadComponent: () => import('./features/reservations/pages/reservations-list.page').then(m => m.ReservationsListPage)
      },
      {
        path: 'users',
        canActivate: [roleGuard],                  
        data: { roles: ['BIBLIOTHECAIRE'] },             
        loadComponent: () => import('./features/users/pages/users-list.page').then(m => m.UsersListPage)
      },
      {
        path: 'fines',
        loadComponent: () => import('./features/fines/pages/fines-list.page').then(m => m.FinesListPage)
      },
      {
        path: 'subscriptions',
        loadComponent: () => import('./features/subscriptions/pages/subscriptions-list.page').then(m => m.SubscriptionsListPage)
      },
      {
        path: 'notifications',
        loadComponent: () => import('./features/notifications/pages/notifications-list.page').then(m => m.NotificationsListPage)
      },
      {
        path: 'reports',
        canActivate: [roleGuard],                  
        data: { roles: ['BIBLIOTHECAIRE'] },        
        loadComponent: () => import('./features/reports/pages/reports-dashboard.page').then(m => m.ReportsDashboardPage)
      }
    ]
  },
  {
    path: 'login',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/login/login').then(m => m.LoginComponent)
  },
  // P3.5 : vraie page 404 (au lieu d'un redirect silencieux vers /books).
  {
    path: '404',
    loadComponent: () => import('./shared/components/not-found/not-found.component').then(m => m.NotFoundComponent)
  },
  { path: '**', redirectTo: '404' }
];
