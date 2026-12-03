import { Routes } from '@angular/router';
import { authGuard } from '@core/auth/auth.guard';
import { roleGuard } from '@core/auth/role.guard';
import { UserRole } from '@core/models/user.model';
import { PageTitleCopy } from '@core/content/page-titles.content';

const T = PageTitleCopy.text;

/**
 * Admin area, lazy-loaded under `/admin` (W7-02). Every screen is its own chunk
 * and keeps its own guards; redirects are absolute so they read the same as the old table.
 */
const ADMIN = [UserRole.ADMIN];

export const ADMIN_ROUTES: Routes = [
  { path: '', redirectTo: '/admin/dashboard', pathMatch: 'full' },
  { path: 'dashboard', title: T.adminDashboard, loadComponent: () => import('./dashboard/dashboard.component').then((m) => m.DashboardComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'users', title: T.adminUsers, loadComponent: () => import('./users/users.component').then((m) => m.UsersComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'messages', title: T.adminMessages, loadComponent: () => import('./messages/messages.component').then((m) => m.MessagesComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'payouts', title: T.adminPayouts, loadComponent: () => import('./payouts/payouts.component').then((m) => m.PayoutsComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'flagged', title: T.adminFlagged, loadComponent: () => import('./flagged/flagged.component').then((m) => m.FlaggedComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'sentiment', title: T.adminSentiment, loadComponent: () => import('./sentiment/sentiment.component').then((m) => m.SentimentComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'settings', title: T.adminSettings, loadComponent: () => import('./settings/settings.component').then((m) => m.SettingsComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'announcements', title: T.adminAnnouncements, loadComponent: () => import('./announcements/announcements.component').then((m) => m.AnnouncementsComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'notifications', title: T.adminNotifications, loadComponent: () => import('./notifications/notifications.component').then((m) => m.NotificationsComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'profile', title: T.adminProfile, loadComponent: () => import('./profile/profile.component').then((m) => m.ProfileComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'colleges', title: T.adminColleges, loadComponent: () => import('./colleges/colleges.component').then((m) => m.CollegesComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'reports', title: T.adminReports, loadComponent: () => import('./reports/reports.component').then((m) => m.ReportsComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'revenue', title: T.adminRevenue, loadComponent: () => import('./revenue/revenue.component').then((m) => m.RevenueComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
  { path: 'courses', title: T.adminCourses, loadComponent: () => import('./courses/courses.component').then((m) => m.CoursesComponent), canActivate: [authGuard, roleGuard], data: { roles: ADMIN } },
];
