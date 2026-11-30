import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { PublicHeaderComponent } from '@shared/components/public-header/public-header.component';
import { StatCardComponent } from '@shared/components/stat-cards/stat-card.component';
import { PublicCourseService } from '@core/services/public-course.service';
import { INSTRUCTOR_PROFILE } from '@core/content/instructor-profile.content';
import { InstructorProfile } from '@core/models/public-course.model';

/**
 * W8-15 (spec §11.2 SCR-62; A-29; AC-26, AC-27): the public instructor profile at /instructors/:id.
 * Shows only what `GET /api/instructors/{id}` returns — public fields, server aggregates and the
 * teacher's LIVE courses, each opening the public course page. Every ineligible teacher answers the
 * same 404 (W8-12), so the page has one not-found state. Landing top bar, no role shell.
 */
@Component({
  selector: 'app-instructor-profile',
  standalone: true,
  imports: [CommonModule, RouterModule, PublicHeaderComponent, StatCardComponent],
  templateUrl: './instructor-profile.component.html',
  styleUrls: ['./instructor-profile.component.scss'],
})
export class InstructorProfileComponent implements OnInit {
  protected readonly copy = INSTRUCTOR_PROFILE;

  loading = true;
  notFound = false;
  profile: InstructorProfile | null = null;

  constructor(
    private route: ActivatedRoute,
    private publicCourses: PublicCourseService,
    private cdr: ChangeDetectorRef,
  ) {}

  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => this.load(Number(params.get('id'))));
  }

  private load(id: number): void {
    this.loading = true;
    this.notFound = false;
    this.profile = null;
    this.publicCourses.getInstructor(id).subscribe({
      next: (profile) => {
        this.profile = profile;
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.notFound = true;
        this.loading = false;
        this.cdr.markForCheck();
      },
    });
  }

  get hasRating(): boolean {
    return !!this.profile && this.profile.stats.ratingCount > 0 && this.profile.stats.ratingAverage !== null;
  }

  get affiliation(): string {
    return [this.profile?.department, this.profile?.college].filter(Boolean).join(' · ');
  }

  count(n: number): string {
    return n.toLocaleString('en-IN');
  }

  initials(title: string): string {
    return title.split(' ').filter(Boolean).slice(0, 2).map((w) => w[0]?.toUpperCase()).join('');
  }

  isPaid(price: number | null): boolean {
    return Number(price) > 0;
  }
}
