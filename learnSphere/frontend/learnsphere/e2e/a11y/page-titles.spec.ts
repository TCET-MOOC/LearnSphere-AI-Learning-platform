/**
 * Page titles in the browser (H-04; WCAG 2.4.2 Page Titled). The route table test
 * (`app.routes.spec.ts`) proves every route has its own title; this proves the browser shows it:
 * after the screen renders, `document.title` names the screen, then the product. Before H-04 every
 * screen kept index.html's "LearnSphere AI — Online Learning Platform".
 */
import { test, expect } from '@playwright/test';
import { CAPTURED_CONTRACTS } from '../visual/screen-contracts';
import { EXTRA_SCREENS } from './extra-screens';
import { openScreen } from './open-screen';

test.describe.configure({ mode: 'parallel' });
test.use({ viewport: { width: 1280, height: 900 } });

const PRODUCT_TITLE = 'LearnSphere AI — Online Learning Platform';

const screens = [
  ...CAPTURED_CONTRACTS,
  ...EXTRA_SCREENS.map((s) => ({ ...s, slug: s.id.toLowerCase() })),
];

for (const contract of screens) {
  test(`${contract.id} ${contract.title} has its own page title`, async ({ page }) => {
    await openScreen(page, contract, 'light');
    if (contract.route === '/') {
      await expect(page).toHaveTitle(PRODUCT_TITLE);
    } else {
      await expect(page).toHaveTitle(/^\S.* — LearnSphere AI$/);
      await expect(page).not.toHaveTitle(PRODUCT_TITLE);
    }
  });
}
