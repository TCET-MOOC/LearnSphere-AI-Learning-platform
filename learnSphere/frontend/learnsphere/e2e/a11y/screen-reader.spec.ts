/**
 * Screen-reader spot checks (H-04; `Docs/a11y-audit.md` §4). Each test asserts the accessibility
 * tree — the roles, names, states and live regions a screen reader reads out — for one checklist
 * flow, on the same stubbed API as the visual baseline. They do not replace listening with
 * NVDA/VoiceOver; they keep what was checked from regressing.
 */
import { test, expect, Page } from '@playwright/test';
import { CAPTURED_CONTRACTS } from '../visual/screen-contracts';
import { openScreen } from './open-screen';

const screen = (id: string) => CAPTURED_CONTRACTS.find((c) => c.id === id)!;

test.use({ viewport: { width: 1280, height: 900 } });

const problem = (page: Page, url: RegExp, status: number, detail: string) =>
  page.route(url, (route) =>
    route.request().method() === 'OPTIONS'
      ? route.fallback()
      : route.fulfill({
          status,
          headers: {
            'access-control-allow-origin': route.request().headers()['origin'] ?? 'http://127.0.0.1:4200',
            'access-control-allow-credentials': 'true',
            'content-type': 'application/problem+json',
          },
          body: JSON.stringify({ status, detail }),
        }),
  );

test('1 sign-in page: title, heading and labelled fields', async ({ page }) => {
  await openScreen(page, screen('SCR-02'), 'light');
  await expect(page).toHaveTitle('Sign in — LearnSphere AI');
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
  await expect(page.getByRole('textbox', { name: 'College Email' })).toBeVisible();
  await expect(page.getByRole('textbox', { name: 'Password' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Sign In' })).toBeVisible();
});

test('2 failed sign-in: the error is an alert, read without moving focus', async ({ page }) => {
  await openScreen(page, screen('SCR-02'), 'light', {
    stubs: (p) => problem(p, /\/api\/auth\/login$/, 401, 'Invalid email or password'),
  });
  await page.getByRole('textbox', { name: 'College Email' }).fill('student@learnsphere.com');
  await page.getByRole('textbox', { name: 'Password' }).fill('Wr0ng!Passw0rd');
  await page.getByRole('textbox', { name: 'Password' }).press('Enter');
  await expect(page.getByRole('alert')).toContainText('Invalid email or password');
  await expect(page.getByRole('textbox', { name: 'Password' })).toBeFocused();
});

test('3 student area: navigation landmark with named links', async ({ page }) => {
  await openScreen(page, screen('SCR-10'), 'light');
  await expect(page).toHaveTitle('Student dashboard — LearnSphere AI');
  const nav = page.getByRole('navigation').filter({ has: page.getByRole('link', { name: /Notes/ }) }).first();
  await expect(nav.getByRole('link', { name: /Notes/ })).toBeVisible();
  await expect(page.getByRole('main')).toHaveCount(1);
});

test('4 player: lecture heading and a named playlist that says which lecture is playing', async ({ page }) => {
  await openScreen(page, screen('SCR-13'), 'light');
  await expect(page.getByRole('heading', { level: 1, name: 'What machine learning actually solves' })).toBeVisible();
  await expect(page.getByRole('button', { name: /^1 What machine learning actually solves .*Playing$/ })).toBeVisible();
  await expect(page.getByRole('button', { name: /^2 Features, labels and leakage/ })).toBeVisible();
});

test('5 quiz: options form a radio group named by the question; the choice is checked', async ({ page }) => {
  await openScreen(page, screen('SCR-17'), 'light');
  await page.locator('button.btn--primary').first().click();
  const group = page.getByRole('radiogroup', { name: 'Which split prevents test-set leakage?' });
  await expect(group.getByRole('radio')).toHaveCount(3);
  await group.getByRole('radio', { name: 'Split, then scale' }).check();
  await expect(group.getByRole('radio', { name: 'Split, then scale' })).toBeChecked();
});

test('6 course rating: each star is a named toggle that reports the chosen rating', async ({ page }) => {
  await openScreen(page, screen('SCR-12'), 'light');
  await page.getByRole('button', { name: /^Reviews & Feedback/ }).click();
  const four = page.getByRole('button', { name: 'Rate 4 out of 5' });
  await four.click();
  await expect(four).toHaveAttribute('aria-pressed', 'true');
  await expect(page.getByRole('button', { name: 'Rate 5 out of 5' })).toHaveAttribute('aria-pressed', 'false');
});

test('7 certificate preview: a named modal dialog', async ({ page }) => {
  await openScreen(page, screen('SCR-21'), 'light');
  await page.locator('button.btn-link').first().click();
  const dialog = page.getByRole('dialog', { name: 'Official Credential Document' });
  await expect(dialog).toBeVisible();
  await expect(dialog).toHaveAttribute('aria-modal', 'true');
});

test('8 messages: conversations are buttons, the thread is a named log, send is named', async ({ page }) => {
  await openScreen(page, screen('SCR-23'), 'light');
  await expect(page.getByRole('button', { name: /^MI Meera Iyer/ }).first()).toBeVisible();
  await expect(page.getByRole('log', { name: 'Messages in this conversation' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Send message' })).toBeVisible();
});

test('8b messages: a conversation opens from the keyboard', async ({ page }) => {
  await openScreen(page, screen('SCR-23'), 'light');
  const second = page.getByRole('button', { name: /^PN Priya Nair/ });
  await second.focus();
  await page.keyboard.press('Enter');
  await expect(second).toHaveClass(/conv-item--active/);
});

test('10 course editor: every field has a label', async ({ page }) => {
  await openScreen(page, screen('SCR-32'), 'light');
  for (const name of ['Title', 'Description', 'Department', 'Thumbnail URL']) {
    await expect(page.getByRole('textbox', { name, exact: true })).toBeVisible();
  }
  await expect(page.getByRole('spinbutton', { name: 'Price (0 = free)' })).toBeVisible();
  await expect(page.getByRole('combobox', { name: 'Status' })).toBeVisible();
});

test('11 admin users: a named table with column headers', async ({ page }) => {
  await openScreen(page, screen('SCR-51'), 'light');
  const table = page.getByRole('table', { name: 'Users' });
  for (const name of ['User Profile', 'Role', 'Status', 'Actions']) {
    await expect(table.getByRole('columnheader', { name })).toBeVisible();
  }
  await expect(table.getByRole('button', { name: 'Flag account' }).first()).toBeVisible();
});

/** 1.4.10 Reflow: at 320 CSS px (400 % of 1280) nothing needs horizontal scrolling. */
for (const id of ['SCR-10', 'SCR-13', 'SCR-17']) {
  test(`12 reflow at 320 px: ${id} ${screen(id).title} has no horizontal scroll`, async ({ page }) => {
    await page.setViewportSize({ width: 320, height: 800 });
    await openScreen(page, screen(id), 'light');
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(overflow).toBeLessThanOrEqual(0);
  });
}
