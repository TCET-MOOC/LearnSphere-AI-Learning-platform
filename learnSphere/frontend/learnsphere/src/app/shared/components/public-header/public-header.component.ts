import { Component } from '@angular/core';
import { RouterModule } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';
import { PUBLIC_HEADER_BRAND, PUBLIC_HEADER_COPY } from '@core/content/public-header.content';

/**
 * W8-14: the landing page's top bar (logo, links, Log in / Sign up, phone drawer) for signed-out
 * public pages: the course page (SCR-12 public state) and the instructor profile (SCR-62).
 * Same markup, copy and breakpoints as the landing header (approved 360 px design, 2026-11-02).
 */
@Component({
  selector: 'app-public-header',
  standalone: true,
  imports: [RouterModule, LucideAngularModule],
  templateUrl: './public-header.component.html',
  styleUrls: ['./public-header.component.scss'],
})
export class PublicHeaderComponent {
  protected readonly ui = PUBLIC_HEADER_BRAND;
  readonly copy = PUBLIC_HEADER_COPY;
  isMobileMenuOpen = false;

  toggleMobileMenu(): void {
    this.isMobileMenuOpen = !this.isMobileMenuOpen;
  }
}
