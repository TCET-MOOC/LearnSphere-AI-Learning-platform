/**
 * W8-16 (A-05; BR-24; spec §6): stored transcripts end to end, on the stubbed API.
 * A teacher writes a lesson's transcript in the course editor and it is still there when the editor
 * is reopened (it went to `PUT /teacher/contents/{id}/transcript`); a student's player shows that
 * stored text, says "No transcript yet" for a lesson without one, and asks for the AI summary by
 * `contentId` without sending any transcript text.
 */
import { test, expect, Page, Route } from '@playwright/test';
import { LECTURES, installApiStubs, seedSession } from '../visual/api-stubs';

test.use({ viewport: { width: 1280, height: 900 } });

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

const passOptions = (route: Route) => route.request().method() === 'OPTIONS';

/** The real lecture list carries each lesson's CourseContent id (LectureResponseDto). */
async function lecturesWithContentIds(page: Page) {
  const withIds = LECTURES.map((l) => ({ ...l, contentId: l.id }));
  await page.route(/\/api\/courses\/1\/lectures$/, (route) => (passOptions(route) ? route.fallback() : json(route, withIds)));
  await page.route(/\/api\/student\/courses\/1\/lectures\/\d+$/, (route) => {
    if (passOptions(route)) return route.fallback();
    const id = Number(new URL(route.request().url()).pathname.split('/').pop());
    return json(route, withIds.find((l) => l.id === id) ?? withIds[0]);
  });
}

test('a teacher saves a lesson transcript and it is there when the editor reopens', async ({ page }) => {
  await installApiStubs(page, 'teacher');
  await seedSession(page, 'teacher', 'light');
  await lecturesWithContentIds(page);

  // A tiny server: the transcript changes only through PUT.
  let stored: string | null = null;
  const puts: unknown[] = [];
  await page.route(/\/api\/(teacher\/)?contents\/1\/transcript$/, (route) => {
    if (passOptions(route)) return route.fallback();
    const req = route.request();
    if (req.method() === 'PUT') {
      const body = req.postDataJSON() as { transcript: string };
      puts.push(body);
      stored = body.transcript.trim();
    }
    return json(route, { contentId: 1, available: stored !== null, transcript: stored, updatedAt: stored ? '2026-11-30T10:00:00Z' : null });
  });

  await page.goto('/teacher/courses/1/manage', { waitUntil: 'domcontentloaded' });
  await page.getByRole('button', { name: 'Transcript', exact: true }).first().click();
  const area = page.locator('textarea.transcript-input');
  await expect(area).toHaveValue('');
  await expect(page.getByRole('button', { name: 'Save transcript' })).toBeDisabled();

  await area.fill('[00:00] Welcome.\n[00:42] A model learns a mapping.');
  await page.getByRole('button', { name: 'Save transcript' }).click();
  await expect(area).toHaveCount(0);
  expect(puts).toEqual([{ transcript: '[00:00] Welcome.\n[00:42] A model learns a mapping.' }]);

  await page.getByRole('button', { name: 'Transcript', exact: true }).first().click();
  await expect(page.locator('textarea.transcript-input')).toHaveValue('[00:00] Welcome.\n[00:42] A model learns a mapping.');
});

test('the player shows the stored transcript, the empty state, and summarizes by contentId', async ({ page }) => {
  await installApiStubs(page, 'student');
  await seedSession(page, 'student', 'light');
  await lecturesWithContentIds(page);
  await page.route(/\/api\/contents\/\d+\/playback$/, (route) => {
    if (passOptions(route)) return route.fallback();
    const contentId = Number(new URL(route.request().url()).pathname.split('/')[3]);
    return json(route, { contentId, contentType: 'VIDEO', sourceType: 'YOUTUBE', providerVideoId: 'lesson000001',
      embedUrl: 'about:blank', streamUrl: null, expiresAt: null, durationSeconds: 754 });
  });
  const summaries: unknown[] = [];
  await page.route(/\/api\/ai\/summarize-transcript$/, (route) => {
    if (passOptions(route)) return route.fallback();
    summaries.push(route.request().postDataJSON());
    return json(route, { available: true, aiPowered: true, model: 'm', summaryParagraph: 'ML maps inputs to outputs.',
      keyTakeaways: ['Models learn from examples'], formulaAndCode: [] });
  });

  await page.goto('/student/courses/1/lectures/1', { waitUntil: 'domcontentloaded' });
  await page.getByRole('button', { name: 'Interactive Transcript' }).click();
  const panel = page.locator('app-interactive-transcript');
  await expect(panel.locator('.cue-text').first()).toHaveText('Welcome. This lesson is about what machine learning actually solves.');
  await expect(panel.locator('.mono-time').nth(1)).toHaveText('00:42');
  await expect(panel).not.toContainText('Scaled Dot-Product'); // the old built-in lines are gone

  await panel.getByTitle('AI Transcript Tools').click();
  await panel.getByRole('button', { name: /Summarize Transcript/ }).click();
  await expect(panel).toContainText('Models learn from examples');
  expect(summaries).toEqual([{ contentId: 1, language: 'English' }]);

  await page.goto('/student/courses/1/lectures/2', { waitUntil: 'domcontentloaded' });
  await page.getByRole('button', { name: 'Interactive Transcript' }).click();
  await expect(page.locator('app-interactive-transcript')).toContainText('No transcript yet.');
});
