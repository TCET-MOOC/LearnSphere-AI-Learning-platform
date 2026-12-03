import { Injectable, inject } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';
import { PageTitleCopy } from '@core/content/page-titles.content';

/**
 * H-04 (WCAG 2.4.2 Page Titled): sets `document.title` from the route's `title` after every
 * navigation, as "<screen> — LearnSphere AI". Screen readers announce it on page load, and it names
 * the browser tab and history entry. A route without a title, and the landing page, get the full
 * product title from index.html.
 */
@Injectable()
export class PageTitleStrategy extends TitleStrategy {
  private readonly title = inject(Title);

  override updateTitle(snapshot: RouterStateSnapshot): void {
    const copy = PageTitleCopy.text;
    const screen = this.buildTitle(snapshot);
    this.title.setTitle(!screen || screen === copy.landing ? copy.landing : `${screen} — ${copy.product}`);
  }
}
