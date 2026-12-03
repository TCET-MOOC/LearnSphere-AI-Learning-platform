/**
 * Keyboard-only paths (W7-08; `spec §7` "keyboard reachable", `PLAN §7` "keyboard-only path for
 * player, quiz and checkout; modals trap focus"). Each test drives the page with Tab / Enter /
 * Space / Escape only — no mouse clicks — on the same stubbed API as the visual baseline.
 */
import { test, expect, Page } from '@playwright/test';
import { CAPTURED_CONTRACTS } from '../visual/screen-contracts';
import { openScreen } from './open-screen';

const screen = (id: string) => CAPTURED_CONTRACTS.find((c) => c.id === id)!;

/** Presses Tab until the focused element matches `selector`; fails if it is never reached. */
async function tabTo(page: Page, selector: string, max = 120): Promise<void> {
  for (let i = 0; i < max; i++) {
    await page.keyboard.press('Tab');
    if (await page.evaluate((s) => !!document.activeElement?.matches(s), selector)) return;
  }
  throw new Error(`"${selector}" was not reached with ${max} Tab presses`);
}

test.use({ viewport: { width: 1280, height: 900 } });

test('player: the playlist is reachable with Tab and Enter opens another lecture', async ({ page }) => {
  await openScreen(page, screen('SCR-13'), 'light');
  await tabTo(page, '.playlist-item:not(.is-current)');
  const before = page.url();
  await page.keyboard.press('Enter');
  await expect(page).not.toHaveURL(before);
  await expect(page).toHaveURL(/\/student\/courses\/1\/lectures\/\d+$/);
});

test('quiz: begin, answer, move on and leave with the keyboard only', async ({ page }) => {
  await openScreen(page, screen('SCR-17'), 'light');
  await tabTo(page, 'button.btn--primary');
  await page.keyboard.press('Enter');

  await tabTo(page, '.option input[type="radio"]');
  await page.keyboard.press('Space');
  await expect(page.locator('.option.selected')).toHaveCount(1);

  await tabTo(page, '.q-nav .btn--primary');
  await page.keyboard.press('Enter');
  await expect(page.locator('.q-counter')).toContainText('Question 2');
});

test('quiz: "Back to assessments" is reachable and works from the keyboard', async ({ page }) => {
  await openScreen(page, screen('SCR-17'), 'light');
  await tabTo(page, 'a.btn--ghost');
  await page.keyboard.press('Enter');
  await expect(page).toHaveURL(/\/student\/assessments$/);
});

test('checkout: the buy button is reachable and Enter opens the payment gateway', async ({ page }) => {
  await page.addInitScript(() => {
    (window as unknown as Record<string, unknown>)['Razorpay'] = class {
      constructor(readonly options: unknown) {}
      on(): void {}
      open(): void {
        (window as unknown as Record<string, unknown>)['__gatewayOpened'] = true;
      }
    };
  });
  // Course 2 is paid (₹899) and the baseline student is not enrolled in it.
  await openScreen(page, screen('SCR-12'), 'light', {
    route: '/student/courses/2',
    stubs: (p) => p.route('**/api/student/courses/2', (r) => r.fulfill({ status: 404, headers: { 'access-control-allow-origin': 'http://127.0.0.1:4200', 'access-control-allow-credentials': 'true' }, body: '{}' })),
  });
  await expect(page.locator('.enroll-btn')).toContainText('Buy Course');
  await tabTo(page, '.enroll-btn');
  await page.keyboard.press('Enter');
  await expect.poll(() => page.evaluate(() => (window as unknown as Record<string, unknown>)['__gatewayOpened'])).toBe(true);
});

test('modal: certificate preview takes focus, keeps it inside, and Escape hands it back', async ({ page }) => {
  await openScreen(page, screen('SCR-21'), 'light');
  await tabTo(page, 'button.btn-link');
  await page.keyboard.press('Enter');

  const dialog = page.getByRole('dialog', { name: 'Official Credential Document' });
  await expect(dialog).toBeVisible();
  await expect(dialog).toHaveAttribute('aria-modal', 'true');
  for (let i = 0; i < 12; i++) {
    await page.keyboard.press('Tab');
    expect(await dialog.evaluate((d) => d.contains(document.activeElement))).toBe(true);
  }

  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);
  expect(await page.evaluate(() => document.activeElement?.matches('button.btn-link'))).toBe(true);
});

// ---------------------------------------------------------------------------------------------
// H-04: sign-in, area navigation and visible focus, keyboard only.
// ---------------------------------------------------------------------------------------------

test('sign-in: fill and submit the login form with the keyboard only', async ({ page }) => {
  await openScreen(page, screen('SCR-02'), 'light');
  await tabTo(page, '#email');
  await page.keyboard.type('student@learnsphere.com');
  await page.keyboard.press('Tab');
  expect(await page.evaluate(() => document.activeElement?.id)).toBe('password');
  await page.keyboard.type('Str0ng!Passw0rd');
  // The submit button is `[disabled]` while the form is invalid and change detection is coalesced
  // to the next frame; Enter must not race that frame (a person cannot press it within ~16 ms).
  await expect(page.locator('button[type="submit"]')).toBeEnabled();
  const login = page.waitForRequest((r) => r.url().endsWith('/api/auth/login') && r.method() === 'POST');
  await page.keyboard.press('Enter');
  expect((await login).postDataJSON()).toMatchObject({ email: 'student@learnsphere.com' });
});

test('navigation: a sidebar link opens its screen and the new page title names it', async ({ page }) => {
  await openScreen(page, screen('SCR-10'), 'light');
  await tabTo(page, 'a[href="/student/notes"]');
  await page.keyboard.press('Enter');
  await expect(page).toHaveURL(/\/student\/notes$/);
  await expect(page).toHaveTitle('Notes — LearnSphere AI');
});

/**
 * WCAG 2.4.7 Focus Visible: on each screen, every one of the first 40 Tab stops shows a focus
 * indicator (an outline or the global focus-ring box-shadow from `styles.scss`).
 */
for (const id of ['SCR-01', 'SCR-02', 'SCR-03', 'SCR-10', 'SCR-12', 'SCR-13', 'SCR-17', 'SCR-30', 'SCR-32', 'SCR-50', 'SCR-51']) {
  test(`focus visible: every Tab stop on ${id} ${screen(id).title} shows a focus indicator`, async ({ page }) => {
    await openScreen(page, screen(id), 'light');
    const hidden: string[] = [];
    for (let i = 0; i < 40; i++) {
      await page.keyboard.press('Tab');
      const result = await page.evaluate(() => {
        const el = document.activeElement as HTMLElement | null;
        if (!el || el === document.body) return null;
        const s = getComputedStyle(el);
        const outline = s.outlineStyle !== 'none' && parseFloat(s.outlineWidth) > 0;
        const ring = s.boxShadow !== 'none';
        const name = `${el.tagName.toLowerCase()}${el.id ? '#' + el.id : ''}${el.className && typeof el.className === 'string' ? '.' + el.className.trim().split(/\s+/).join('.') : ''}`;
        return { visible: outline || ring, name };
      });
      if (result && !result.visible) hidden.push(result.name);
    }
    expect([...new Set(hidden)]).toEqual([]);
  });
}
