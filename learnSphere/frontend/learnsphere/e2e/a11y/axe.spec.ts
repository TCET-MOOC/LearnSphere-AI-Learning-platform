/**
 * Accessibility gate (W7-08; `spec §7`, `PLAN §7` Accessibility, `[G-F15]`).
 *
 * axe-core (WCAG 2.1 A/AA) on every routed screen contract at 360/768/1280 px in both themes,
 * rendered from the same stubbed API and seeded session as the visual baseline. H-04 added the
 * state contracts (in-player quiz, live room states, settings, public course) and the routes no
 * contract opens (`extra-screens.ts`), so every screen route is audited. Any violation
 * fails: labels, names, contrast, ARIA structure and focusable scroll regions — except the one
 * recorded exception below.
 */
import { test, expect, Page } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';
import { CAPTURED_CONTRACTS, ScreenContract, THEMES, VIEWPORTS } from '../visual/screen-contracts';
import { STATE_CONTRACTS } from '../visual/state-contracts';
import { EXTRA_SCREENS } from './extra-screens';
import { openScreen } from './open-screen';

test.describe.configure({ mode: 'parallel' });

interface AuditTarget {
  contract: ScreenContract;
  stubs?: (page: Page) => Promise<void>;
  act?: (page: Page) => Promise<void>;
  ready?: string;
}

const asContract = (s: { id: string; title: string; route: string; role: ScreenContract['role'] }): ScreenContract => ({
  id: s.id,
  slug: s.id.toLowerCase(),
  title: s.title,
  route: s.route,
  role: s.role,
});

const TARGETS: readonly AuditTarget[] = [
  ...CAPTURED_CONTRACTS.map((contract) => ({ contract })),
  ...STATE_CONTRACTS.map((s) => ({ contract: asContract(s), stubs: s.stub, act: s.act, ready: s.ready })),
  ...EXTRA_SCREENS.map((s) => ({ contract: asContract(s) })),
];

/**
 * Recorded exception (user decision 2026-11-14, TRACKER §4): the light-theme `--text-muted` token
 * stays #94a3b8 to preserve the design (NFR-01), although it is 2.6:1 on white. Only light-theme
 * `color-contrast` findings on text painted with exactly that token (computed `color`, so faded rows
 * that blend it are covered too) are excused. Every other violation — including any other
 * low-contrast colour, and every finding on a page rendered in the dark theme — still fails.
 */
const LIGHT_MUTED_RGB = 'rgb(148, 163, 184)'; // #94a3b8

async function paintedWithMutedToken(page: Page, target: unknown[]): Promise<boolean> {
  const selector = target[target.length - 1];
  if (typeof selector !== 'string') return false;
  return page.evaluate(
    ([s, rgb]) => {
      const el = document.querySelector(s);
      return !!el && getComputedStyle(el).color === rgb;
    },
    [selector, LIGHT_MUTED_RGB] as const,
  );
}

for (const viewport of VIEWPORTS) {
  test.describe(`${viewport.width}px`, () => {
    test.use({ viewport });
    for (const theme of THEMES) {
      for (const { contract, stubs, act, ready } of TARGETS) {
        test(`${contract.id} ${contract.title} — ${theme} is axe clean`, async ({ page }) => {
          await openScreen(page, contract, theme, { stubs });
          if (act) await act(page);
          if (ready) await page.locator(ready).first().waitFor({ state: 'visible', timeout: 15_000 });
          const { violations } = await new AxeBuilder({ page })
            .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'])
            .analyze();

          // Public routes always render light (W1-13), whatever theme was requested; the exception
          // follows the theme the page actually painted.
          const rendered = await page.evaluate(() => document.documentElement.getAttribute('data-theme'));
          const summary: string[] = [];
          for (const v of violations) {
            const nodes = [];
            for (const n of v.nodes) {
              const excused =
                rendered === 'light' &&
                v.id === 'color-contrast' &&
                (await paintedWithMutedToken(page, n.target as unknown[]));
              if (!excused) nodes.push(n);
            }
            if (nodes.length) {
              summary.push(`${v.id} (${nodes.length}): ${nodes.slice(0, 3).map((n) => n.target.join(' ')).join(' | ')}`);
            }
          }
          expect(summary).toEqual([]);
        });
      }
    }
  });
}
