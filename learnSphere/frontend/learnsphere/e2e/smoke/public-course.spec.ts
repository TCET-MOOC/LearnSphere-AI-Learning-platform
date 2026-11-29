/**
 * W8-14 (spec §11.1 SCR-12 public state; A-29; AC-25, AC-28): a signed-out visitor opens a course
 * page, plays the free preview, clicks Enrol, signs in and lands back on the course (as a student,
 * on their own course page). Stubbed API; same harness as the other smoke journeys.
 */
import { test, expect, Route } from '@playwright/test';
import { VISUAL_USERS, installApiStubs, seedSession } from '../visual/api-stubs';

const json = (route: Route, body: unknown, status = 200) =>
  route.fulfill({
    status,
    headers: {
      'access-control-allow-origin': route.request().headers()['origin'] ?? 'http://127.0.0.1:4200',
      'access-control-allow-credentials': 'true',
      'content-type': 'application/json',
    },
    body: JSON.stringify(body),
  });

test('a signed-out visitor previews a course, enrols, signs in and comes back to it', async ({ page }) => {
  await installApiStubs(page, 'public');
  await seedSession(page, 'public', 'light');
  let signedIn = false;
  await page.route('**/api/auth/**', async (route) => {
    if (route.request().method() === 'OPTIONS') return route.fallback();
    const path = new URL(route.request().url()).pathname;
    if (path.endsWith('/auth/login')) {
      signedIn = true;
      return json(route, { token: 'smoke-token', user: VISUAL_USERS.student });
    }
    if (path.endsWith('/auth/refresh')) {
      return signedIn ? json(route, { token: 'smoke-token', user: VISUAL_USERS.student }) : json(route, { code: 'UNAUTHORIZED' }, 401);
    }
    return route.fallback();
  });

  await page.goto('/courses/1');
  await expect(page.locator('h1.overview-title')).toHaveText('Applied Machine Learning');
  await expect(page.getByText("What you'll learn")).toBeVisible();
  await expect(page.locator('app-sidebar')).toHaveCount(0);

  await page.getByRole('button', { name: 'Preview' }).click();
  await expect(page.locator('iframe.preview-frame')).toBeVisible();
  await page.getByRole('button', { name: 'Close preview' }).click();

  await page.locator('button.enrol-btn').click();
  await expect(page).toHaveURL(/\/login\?redirectTo=%2Fcourses%2F1$/);

  await page.locator('#email').fill('student@learnsphere.test');
  await page.locator('#password').fill('Smoke@2026');
  await page.locator('button[type="submit"]').click();

  // Back on the course: a signed-in student is sent to their own course page.
  await expect(page).toHaveURL(/\/student\/courses\/1$/);
});
