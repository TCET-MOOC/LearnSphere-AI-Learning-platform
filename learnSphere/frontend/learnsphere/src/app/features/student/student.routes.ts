import { Routes } from '@angular/router';
import { authGuard } from '@core/auth/auth.guard';
import { roleGuard } from '@core/auth/role.guard';
import { UserRole } from '@core/models/user.model';
import { PageTitleCopy } from '@core/content/page-titles.content';

const T = PageTitleCopy.text;

/**
 * Student area, lazy-loaded under `/student` (W7-02). Every screen is its own chunk
 * and keeps its own guards; redirects are absolute so they read the same as the old table.
 */
const STUDENT = [UserRole.STUDENT];

export const STUDENT_ROUTES: Routes = [
  { path: '', redirectTo: '/student/dashboard', pathMatch: 'full' },
  { path: 'dashboard', title: T.studentDashboard, loadComponent: () => import('./dashboard/dashboard.component').then((m) => m.DashboardComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'courses', title: T.studentCourses, loadComponent: () => import('./courses/courses.component').then((m) => m.CoursesComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'explore', title: T.studentExplore, loadComponent: () => import('./explore/explore.component').then((m) => m.ExploreComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'courses/:id', title: T.studentCourseDetail, loadComponent: () => import('./courses/course-details/course-detail.component').then((m) => m.CourseDetailComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'courses/:courseId/player', title: T.studentPlayer, loadComponent: () => import('./courses/lecture/player-resolver.component').then((m) => m.PlayerResolverComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'courses/:courseId/lectures/:lectureId', title: T.studentLecture, loadComponent: () => import('./courses/lecture/lecture.component').then((m) => m.LectureComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  // Legacy lecture link: open that lecture, not the course's resume point (W7-06).
  // H-03: function form (see app.routes.ts verify/certificate).
  { path: 'courses/:courseId/lecture/:lectureId', redirectTo: ({ params }) => `/student/courses/${params['courseId']}/lectures/${params['lectureId']}` },
  { path: 'lectures', redirectTo: '/student/explore', pathMatch: 'full' },
  { path: 'notes', title: T.studentNotes, loadComponent: () => import('./notes/notes.component').then((m) => m.NotesComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'bookmarks', title: T.studentBookmarks, loadComponent: () => import('./bookmarks/bookmarks.component').then((m) => m.BookmarksComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'messages', title: T.studentMessages, loadComponent: () => import('./messages/messages.component').then((m) => m.MessagesComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'leaderboard', title: T.studentLeaderboard, loadComponent: () => import('./leaderboard/leaderboard.component').then((m) => m.LeaderboardComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'discussion', title: T.studentDiscussion, loadComponent: () => import('./discussion/discussion.component').then((m) => m.DiscussionComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'certificates', title: T.studentCertificates, loadComponent: () => import('./certificates/certificates.component').then((m) => m.CertificatesComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'purchases', title: T.studentPurchases, loadComponent: () => import('./purchases/purchases.component').then((m) => m.PurchasesComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'live', title: T.studentLive, loadComponent: () => import('./live/live.component').then((m) => m.StudentLiveComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'live/:id', title: T.studentLiveRoom, loadComponent: () => import('./live/live-room.component').then((m) => m.StudentLiveRoomComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'assessments', title: T.studentAssessments, loadComponent: () => import('./assessments/assessments.component').then((m) => m.AssessmentsComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'assessments/:id', title: T.studentQuiz, loadComponent: () => import('./assessments/quiz/quiz.component').then((m) => m.QuizComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'settings', title: T.studentSettings, loadComponent: () => import('./settings/settings.component').then((m) => m.SettingsComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'announcements', title: T.studentAnnouncements, loadComponent: () => import('./announcements/announcements.component').then((m) => m.AnnouncementsComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'notifications', title: T.studentNotifications, loadComponent: () => import('./notifications/notifications.component').then((m) => m.NotificationsComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
  { path: 'profile', title: T.studentProfile, loadComponent: () => import('./profile/profile.component').then((m) => m.ProfileComponent), canActivate: [authGuard, roleGuard], data: { roles: STUDENT } },
];
