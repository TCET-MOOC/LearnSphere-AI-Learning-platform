/**
 * Routed screens that neither a screen contract (`e2e/visual/screen-contracts.ts`) nor a state
 * contract (`e2e/visual/state-contracts.ts`) opens (H-04). With them the accessibility gate covers
 * every route in `app.routes.ts` and the role route files except redirects and
 * `/student/courses/:courseId/player`, which only forwards to the lecture player (SCR-13).
 */
import { ScreenRole } from '../visual/screen-contracts';

export interface ExtraScreen {
  id: string;
  title: string;
  route: string;
  role: ScreenRole;
}

export const EXTRA_SCREENS: readonly ExtraScreen[] = [
  { id: 'A11Y-verify-result', title: 'Certificate verification result', route: '/verify-certificate/LS-2026-0001', role: 'public' },
  { id: 'A11Y-not-found', title: 'Page not found', route: '/no-such-page', role: 'public' },
  { id: 'A11Y-student-explore', title: 'Explore courses', route: '/student/explore', role: 'student' },
  { id: 'A11Y-teacher-new-course', title: 'New course', route: '/teacher/courses/new', role: 'teacher' },
  { id: 'A11Y-teacher-discussion', title: 'Discussion (teacher)', route: '/teacher/discussion', role: 'teacher' },
  { id: 'A11Y-teacher-messages', title: 'Messages (teacher)', route: '/teacher/messages', role: 'teacher' },
  { id: 'A11Y-teacher-announcements', title: 'Announcements (teacher)', route: '/teacher/announcements', role: 'teacher' },
  { id: 'A11Y-teacher-notifications', title: 'Notifications (teacher)', route: '/teacher/notifications', role: 'teacher' },
  { id: 'A11Y-admin-notifications', title: 'Notifications (admin)', route: '/admin/notifications', role: 'admin' },
];
