/**
 * H-04 (WCAG 2.4.2 Page Titled): the browser tab and the screen reader's page announcement name the
 * screen, not just the product. Before H-04 every route kept the one static `<title>` of index.html.
 */
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter, Router, TitleStrategy } from '@angular/router';
import { PageTitleStrategy } from './page-title.strategy';
import { PageTitleCopy } from '@core/content/page-titles.content';

@Component({ template: '' })
class BlankComponent {}

describe('PageTitleStrategy (H-04)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: '', component: BlankComponent, title: PageTitleCopy.text.landing },
          { path: 'notes', component: BlankComponent, title: 'Notes' },
          { path: 'untitled', component: BlankComponent },
        ]),
        { provide: TitleStrategy, useClass: PageTitleStrategy },
      ],
    });
  });

  async function titleAfter(url: string): Promise<string> {
    await TestBed.inject(Router).navigateByUrl(url);
    return TestBed.inject(Title).getTitle();
  }

  it('names the screen first, then the product', async () => {
    expect(await titleAfter('/notes')).toBe('Notes — LearnSphere AI');
  });

  it('keeps the full product title on the landing page', async () => {
    expect(await titleAfter('/')).toBe('LearnSphere AI — Online Learning Platform');
  });

  it('falls back to the product title for a route without one', async () => {
    await titleAfter('/notes');
    expect(await titleAfter('/untitled')).toBe('LearnSphere AI — Online Learning Platform');
  });
});
