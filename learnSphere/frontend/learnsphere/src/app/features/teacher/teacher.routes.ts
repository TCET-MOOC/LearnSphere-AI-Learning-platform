import { Routes } from '@angular/router';
import { authGuard } from '@core/auth/auth.guard';
import { roleGuard } from '@core/auth/role.guard';
import { UserRole } from '@core/models/user.model';
import { PageTitleCopy } from '@core/content/page-titles.content';

const T = PageTitleCopy.text;

/**
 * Teacher area, lazy-loaded under `/teacher` (W7-02). Every screen is its own chunk
 * and keeps its own guards; redirects are absolute so they read the same as the old table.
 */
const TEACHER = [UserRole.TEACHER];

export const TEACHER_ROUTES: Routes = [
  { path: '', redirectTo: '/teacher/dashboard', pathMatch: 'full' },
  { path: 'dashboard', title: T.teacherDashboard, loadComponent: () => import('./dashboard/dashboard.component').then((m) => m.DashboardComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'courses', title: T.teacherCourses, loadComponent: () => import('./courses/courses.component').then((m) => m.CoursesComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'students', title: T.teacherStudents, loadComponent: () => import('./students/students.component').then((m) => m.StudentsComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'courses/new', title: T.teacherNewCourse, loadComponent: () => import('./courses/course-management/course-management.component').then((m) => m.CourseManagementComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'courses/:id/manage', title: T.teacherCourseEditor, loadComponent: () => import('./courses/course-management/course-management.component').then((m) => m.CourseManagementComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'upload', title: T.teacherUpload, loadComponent: () => import('./upload/upload.component').then((m) => m.UploadComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'assessments', title: T.teacherAssessments, loadComponent: () => import('./assessments/assessments.component').then((m) => m.TeacherAssessmentsComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'discussion', title: T.teacherDiscussion, loadComponent: () => import('./discussion/discussion.component').then((m) => m.DiscussionComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'messages', title: T.teacherMessages, loadComponent: () => import('./messages/messages.component').then((m) => m.MessagesComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'live', title: T.teacherLive, loadComponent: () => import('./live/live.component').then((m) => m.LiveComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'trending', title: T.teacherTrending, loadComponent: () => import('./trending/trending.component').then((m) => m.TrendingComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'royalties', title: T.teacherRoyalties, loadComponent: () => import('./royalties/royalties.component').then((m) => m.RoyaltiesComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'settings', title: T.teacherSettings, loadComponent: () => import('./settings/settings.component').then((m) => m.SettingsComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'announcements', title: T.teacherAnnouncements, loadComponent: () => import('./announcements/announcements.component').then((m) => m.AnnouncementsComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'notifications', title: T.teacherNotifications, loadComponent: () => import('./notifications/notifications.component').then((m) => m.NotificationsComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
  { path: 'profile', title: T.teacherProfile, loadComponent: () => import('./profile/profile.component').then((m) => m.ProfileComponent), canActivate: [authGuard, roleGuard], data: { roles: TEACHER } },
];
