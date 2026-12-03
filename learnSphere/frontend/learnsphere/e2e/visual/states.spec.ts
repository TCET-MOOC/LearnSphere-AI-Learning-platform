/**
 * State baselines (W7-13; NFR-01 "Playwright screenshot baseline at 360/768/1280 px for every
 * changed screen"). The 46 screen contracts in `visual.spec.ts` capture each route in its
 * default state. This file adds the states those captures cannot reach:
 *   - the in-player quiz (W4-11) opened over the lecture player;
 *   - the live room scheduled / ended / live-but-connecting states (W5-10);
 *   - the student, teacher and admin settings screens rebuilt in W7-12 (no route contract).
 *
 * Same determinism as `visual.spec.ts`: stubbed API, fixed clock, seeded session and theme,
 * webfonts loaded, network idle, animations disabled.
 */
import { test, expect } from '@playwright/test';
import { THEMES, VIEWPORTS } from './screen-contracts';
import { installApiStubs, seedSession } from './api-stubs';
import { STATE_CONTRACTS } from './state-contracts';

test.describe.configure({ mode: 'parallel' });

for (const viewport of VIEWPORTS) {
  test.describe(`${viewport.width}x${viewport.height}`, () => {
    test.use({ viewport });

    for (const theme of THEMES) {
      for (const state of STATE_CONTRACTS) {
        test(`${state.id} ${state.title} — ${theme}`, async ({ page }) => {
          const misses = await installApiStubs(page, state.role);
          if (state.stub) await state.stub(page);
          await seedSession(page, state.role, theme);
          await page.clock.setFixedTime(new Date('2026-10-25T09:00:00Z'));
          await page.emulateMedia({ colorScheme: theme });

          await page.goto(state.route, { waitUntil: 'domcontentloaded' });
          await page.waitForLoadState('networkidle');
          if (state.act) await state.act(page);
          await page.locator(state.ready).first().waitFor({ state: 'visible', timeout: 15_000 });

          await page.evaluate(async () => {
            await Promise.all(
              ['400 16px "Inter"', '500 16px "Inter"', '600 16px "Inter"', '700 16px "Inter"',
                '500 16px "Plus Jakarta Sans"', '600 16px "Plus Jakarta Sans"', '700 16px "Plus Jakarta Sans"',
                '800 16px "Plus Jakarta Sans"'].map((f) => document.fonts.load(f)),
            );
            await document.fonts.ready;
          });
          await page.waitForLoadState('networkidle');
          await page.waitForTimeout(400);

          await expect(page).toHaveScreenshot(`${state.id}-${viewport.width}-${theme}.png`, {
            fullPage: true,
            animations: 'disabled',
            caret: 'hide',
            maxDiffPixelRatio: 0.002,
          });

          expect([...misses], `${state.id} requested endpoints the stub table does not model`).toEqual([]);
        });
      }
    }
  });
}
