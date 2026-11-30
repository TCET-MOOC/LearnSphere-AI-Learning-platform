/**
 * W8-15 (spec §11.2 SCR-62; A-29; AC-26): a signed-out visitor goes from a course page to its
 * instructor's profile and on to another of their courses; an ineligible or unknown instructor
 * shows the not-found state; and a teacher's headline, saved through `PUT /users/me`, is still
 * there after a full reload. Stubbed API; same harness as the other smoke journeys.
 */
import { test, expect, Route } from '@playwright/test';
import { COURSES, VISUAL_USERS, installApiStubs, seedSession } from '../visual/api-stubs';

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

test('a signed-out visitor goes course page → instructor → another course', async ({ page }) => {
  await installApiStubs(page, 'public');
  await seedSession(page, 'public', 'light');
  // The stub table answers every /courses/:id with course 1; give course 2 its own title.
  await page.route('**/api/courses/2', (route) =>
    route.request().method() === 'OPTIONS'
      ? route.fallback()
      : json(route, { ...COURSES[0], id: 2, title: 'Design Systems in Practice', subtitle: null, price: 0 }),
  );

  await page.goto('/courses/1');
  await expect(page.locator('h1.overview-title')).toHaveText('Applied Machine Learning');
  await page.getByRole('link', { name: 'Meera Iyer' }).click();

  await expect(page).toHaveURL(/\/instructors\/2$/);
  await expect(page.locator('h1.profile-name')).toHaveText('Meera Iyer');
  await expect(page.getByText('Machine learning lecturer')).toBeVisible();
  await expect(page.locator('app-sidebar')).toHaveCount(0);
  await expect(page.locator('app-stat-card')).toHaveCount(3);

  await page.getByRole('link', { name: /Design Systems in Practice/ }).click();
  await expect(page).toHaveURL(/\/courses\/2$/);
  await expect(page.locator('h1.overview-title')).toHaveText('Design Systems in Practice');
});

test('an unknown or ineligible instructor shows the not-found state', async ({ page }) => {
  await installApiStubs(page, 'public');
  await seedSession(page, 'public', 'light');
  await page.route('**/api/instructors/77', (route) =>
    route.request().method() === 'OPTIONS'
      ? route.fallback()
      : json(route, { type: 'about:blank', title: 'Not Found', status: 404, detail: 'Instructor not found' }, 404),
  );

  await page.goto('/instructors/77');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('This instructor profile is not available.');
  await expect(page.locator('app-stat-card')).toHaveCount(0);
  await expect(page.getByRole('link', { name: 'Back to LearnSphere' })).toHaveAttribute('href', '/');
});

test.describe('teacher headline', () => {
  test.use({ viewport: { width: 1280, height: 900 } });

  test('a saved headline survives a reload', async ({ page }) => {
    await installApiStubs(page, 'teacher');
    await seedSession(page, 'teacher', 'light');

    // A tiny server: the stored profile changes only through PUT /users/me.
    let stored = { ...VISUAL_USERS.teacher, bio: 'Original bio', headline: null } as Record<string, unknown>;
    const puts: Record<string, unknown>[] = [];
    await page.route('**/api/users/me', async (route) => {
      const req = route.request();
      if (req.method() === 'OPTIONS') return route.fallback();
      if (req.method() === 'PUT') {
        const body = req.postDataJSON();
        puts.push(body);
        stored = { ...stored, ...body };
      }
      return json(route, stored);
    });

    await page.goto('/teacher/profile', { waitUntil: 'domcontentloaded' });
    await page.getByRole('button', { name: 'Edit profile' }).click();
    await page.getByLabel('Headline').fill('Applied ML and MLOps lecturer');
    await page.getByRole('button', { name: 'Save profile' }).click();
    await expect(page.getByRole('button', { name: 'Edit profile' })).toBeVisible();
    expect(puts).toHaveLength(1);
    expect(puts[0]).toMatchObject({ headline: 'Applied ML and MLOps lecturer' });

    await page.reload({ waitUntil: 'domcontentloaded' });
    await expect(page.getByLabel('Headline')).toHaveValue('Applied ML and MLOps lecturer');
  });
});
