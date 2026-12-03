/**
 * State contracts (W7-13): screen states a route capture cannot reach on its own. Shared by the
 * visual baseline (`states.spec.ts`) and the accessibility gate (`e2e/a11y/axe.spec.ts`, H-04).
 */
import { Page } from '@playwright/test';
import { LIVE_ROOM_STATES, stubLiveSession, VISUAL_USERS } from './api-stubs';

type Role = keyof typeof VISUAL_USERS;

export interface StateContract {
  id: string;
  title: string;
  role: Role;
  route: string;
  /** Extra stubs layered over `installApiStubs` (later routes win). */
  stub?: (page: Page) => Promise<void>;
  /** Interaction that reaches the state after the route has rendered. */
  act?: (page: Page) => Promise<void>;
  /** Element that must be visible before the capture. */
  ready: string;
}

const liveSession = (overrides: Record<string, unknown>) => (page: Page) => stubLiveSession(page, overrides);

export const STATE_CONTRACTS: readonly StateContract[] = [
  {
    id: 'STATE-player-quiz',
    title: 'In-player quiz open over the lecture player (W4-11)',
    role: 'student',
    route: '/student/courses/1/lectures/1',
    stub: async (page) => {
      // No content-bound quiz: the overlay falls back to the lecture's quiz
      // (`/assessments/lecture/{id}` → `/assessments/{id}` → `/assessments/{id}/start`).
      await page.route(/\/api\/assessments\/content\/\d+$/, (route) =>
        route.request().method() === 'OPTIONS'
          ? route.fallback()
          : route.fulfill({
              status: 404,
              headers: {
                'access-control-allow-origin': route.request().headers()['origin'] ?? 'http://127.0.0.1:4200',
                'access-control-allow-credentials': 'true',
                'content-type': 'application/problem+json',
              },
              body: JSON.stringify({ status: 404, code: 'NOT_FOUND' }),
            }));
    },
    act: async (page) => {
      await page.getByRole('button', { name: /quiz/i }).filter({ visible: true }).first().click();
    },
    ready: '.post-quiz-overlay .quiz-modal-card',
  },
  {
    id: 'STATE-live-scheduled',
    title: 'Live room — scheduled (W5-10)',
    role: 'student',
    route: '/student/live/1',
    stub: liveSession(LIVE_ROOM_STATES.scheduled),
    ready: '.session-state-card.waiting-card',
  },
  {
    id: 'STATE-live-ended',
    title: 'Live room — ended (W5-10)',
    role: 'student',
    route: '/student/live/1',
    stub: liveSession(LIVE_ROOM_STATES.ended),
    ready: '.session-state-card.ended-card',
  },
  {
    id: 'STATE-live-connecting',
    title: 'Live room — live, stream not ready yet (W5-10)',
    role: 'student',
    route: '/student/live/1',
    stub: liveSession(LIVE_ROOM_STATES.connecting),
    ready: '.session-state-card.connecting-card',
  },
  { id: 'STATE-settings-student', title: 'Student settings (W7-12)', role: 'student', route: '/student/settings', ready: '.settings-card' },
  { id: 'STATE-settings-teacher', title: 'Teacher settings (W7-12)', role: 'teacher', route: '/teacher/settings', ready: '.settings-card' },
  { id: 'STATE-settings-admin', title: 'Admin settings (W7-12)', role: 'admin', route: '/admin/settings', ready: '.settings-card' },
  // W8-14 (spec §11.1): SCR-12 public state — a signed-out visitor on /courses/:id with the landing top bar.
  { id: 'STATE-course-public', title: 'Public course page (SCR-12 public state, W8-14)', role: 'public', route: '/courses/1', ready: '.overview-title' },
];
