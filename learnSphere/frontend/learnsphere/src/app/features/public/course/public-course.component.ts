import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { PublicHeaderComponent } from '@shared/components/public-header/public-header.component';
import { PublicCourseService } from '@core/services/public-course.service';
import { AuthService } from '@core/auth/auth.service';
import { PUBLIC_COURSE } from '@core/content/public-course.content';
import { CourseFeedback } from '@core/models/course.model';
import { CourseOutline, InstructorProfile, OutlineItem, PublicCourse } from '@core/models/public-course.model';

/**
 * W8-14 (spec §11.1 SCR-12 public state; A-29; AC-25, AC-28): the course page a signed-out visitor
 * sees at /courses/:id — overview, outline, instructor card and reviews of a LIVE course, with the
 * landing top bar. Sections without entries are hidden. Only the preview item plays; Enrol/Buy go
 * to login and come back here. A signed-in student is sent to their existing course page.
 */
@Component({
  selector: 'app-public-course',
  standalone: true,
  imports: [CommonModule, RouterModule, PublicHeaderComponent],
  templateUrl: './public-course.component.html',
  styleUrls: ['./public-course.component.scss'],
})
export class PublicCourseComponent implements OnInit {
  protected readonly copy = PUBLIC_COURSE;

  courseId = 0;
  loading = true;
  notFound = false;
  course: PublicCourse | null = null;
  outline: CourseOutline | null = null;
  instructor: InstructorProfile | null = null;
  reviews: CourseFeedback[] = [];

  previewUrl: SafeResourceUrl | null = null;
  previewStream: string | null = null;
  previewError = false;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private publicCourses: PublicCourseService,
    private auth: AuthService,
    private sanitizer: DomSanitizer,
    private cdr: ChangeDetectorRef,
  ) {}

  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => {
      this.courseId = Number(params.get('id'));
      if (this.auth.isAuthenticated && this.auth.currentUser?.role === 'STUDENT') {
        this.router.navigateByUrl(`/student/courses/${this.courseId}`, { replaceUrl: true });
        return;
      }
      this.load();
    });
  }

  private load(): void {
    this.loading = true;
    this.publicCourses.getCourse(this.courseId).subscribe({
      next: (course) => {
        this.course = course;
        forkJoin({
          outline: this.publicCourses.getOutline(this.courseId).pipe(catchError(() => of(null))),
          reviews: this.publicCourses.getReviews(this.courseId).pipe(catchError(() => of([] as CourseFeedback[]))),
          instructor: course.instructor
            ? this.publicCourses.getInstructor(course.instructor.id).pipe(catchError(() => of(null)))
            : of(null),
        }).subscribe(({ outline, reviews, instructor }) => {
          this.outline = outline;
          this.reviews = reviews ?? [];
          this.instructor = instructor;
          this.loading = false;
          this.cdr.markForCheck();
        });
      },
      error: () => {
        this.notFound = true;
        this.loading = false;
        this.cdr.markForCheck();
      },
    });
  }

  get levelLabel(): string | null {
    const level = this.course?.level;
    return level ? this.copy.levels[level] : null;
  }

  get hasRating(): boolean {
    return !!this.course && this.course.stats.ratingCount > 0 && this.course.stats.ratingAverage !== null;
  }

  get isPaid(): boolean {
    return !!this.course && Number(this.course.price) > 0;
  }

  /** 5400 → "1h 30m"; 420 → "7m". */
  formatLength(seconds: number): string {
    const total = Math.max(0, Math.round(seconds / 60));
    const h = Math.floor(total / 60);
    const m = total % 60;
    return h > 0 ? `${h}h ${m}m` : `${m}m`;
  }

  /** Enrol and Buy both need an account; the login page brings the visitor back here. */
  startEnrolment(): void {
    this.router.navigate(['/login'], { queryParams: { redirectTo: `/courses/${this.courseId}` } });
  }

  openPreview(item: OutlineItem): void {
    if (!item.isPreview) return;
    this.previewError = false;
    this.publicCourses.getPlayback(item.contentId).subscribe({
      next: (d) => {
        if (d.sourceType === 'YOUTUBE' && d.embedUrl) {
          this.previewUrl = this.sanitizer.bypassSecurityTrustResourceUrl(d.embedUrl);
        } else if (d.streamUrl) {
          this.previewStream = d.streamUrl;
        } else {
          this.previewError = true;
        }
        this.cdr.markForCheck();
      },
      error: () => {
        this.previewError = true;
        this.cdr.markForCheck();
      },
    });
  }

  closePreview(): void {
    this.previewUrl = null;
    this.previewStream = null;
    this.previewError = false;
  }
}
