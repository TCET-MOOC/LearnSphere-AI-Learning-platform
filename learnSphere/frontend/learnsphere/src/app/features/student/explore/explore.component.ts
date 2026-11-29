import { Component, OnInit, OnDestroy, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { Subject, Subscription, forkJoin } from 'rxjs';
import { debounceTime, distinctUntilChanged } from 'rxjs/operators';
import { StudentService } from '../services/student.service';
import { Course } from '@core/models/course.model';
import { NotificationService } from '@core/services/notification.service';
import { LucideAngularModule } from 'lucide-angular';
import { EXPLORE_CATALOGUE } from '@core/content/explore-catalogue.content';

/** W8-05: catalogue page size. */
const PAGE_SIZE = 24;

type ExploreFilterKey = 'ALL' | 'FREE' | 'PAID';

/**
 * W3-10 / AUD-07: Standalone Explore Courses catalogue.
 * Provides public course discovery, search, filtering, and enrollment actions.
 */
@Component({
  selector: 'app-student-explore',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, LucideAngularModule],
  templateUrl: './explore.component.html',
  styleUrls: ['./explore.component.scss']
})
export class ExploreComponent implements OnInit, OnDestroy {
  loading = true;
  errorMessage: string | null = null;
  courses: Course[] = [];
  /** W8-05: total LIVE courses matching the search and price filter (server count). */
  totalCourses = 0;
  hasMore = false;
  loadingMore = false;
  protected readonly copy = EXPLORE_CATALOGUE;
  private page = 0;
  enrolledCourseIds = new Set<number>();
  enrollingId: number | null = null;
  searchQuery = '';
  activeFilter: ExploreFilterKey = 'ALL';

  private searchSubject = new Subject<string>();
  private searchSub?: Subscription;
  private queryParamSub?: Subscription;

  filters: { key: ExploreFilterKey; label: string }[] = [
    { key: 'ALL', label: 'All Catalog' },
    { key: 'FREE', label: 'Free' },
    { key: 'PAID', label: 'Premium / Paid' }
  ];

  constructor(
    private studentService: StudentService,
    private router: Router,
    private route: ActivatedRoute,
    private notificationService: NotificationService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.searchSub = this.searchSubject.pipe(
      debounceTime(300),
      distinctUntilChanged()
    ).subscribe((q) => {
      this.router.navigate([], {
        relativeTo: this.route,
        queryParams: q ? { search: q } : {},
        queryParamsHandling: 'merge',
        replaceUrl: true
      });
      this.loadCatalog();
    });

    this.queryParamSub = this.route.queryParamMap.subscribe((params) => {
      const q = params.get('search') || '';
      if (q !== this.searchQuery) {
        this.searchQuery = q;
        this.loadCatalog();
      }
    });

    this.loadCatalog();
  }

  ngOnDestroy(): void {
    this.searchSub?.unsubscribe();
    this.queryParamSub?.unsubscribe();
  }

  loadCatalog(): void {
    this.loading = true;
    this.errorMessage = null;
    const q = this.searchQuery.trim();
    this.page = 0;
    forkJoin({
      explore: this.studentService.getCataloguePage({ search: q || undefined, price: this.priceFilter(), page: 0, size: PAGE_SIZE }),
      enrolled: this.studentService.getEnrolledCourses()
    }).subscribe({
      next: ({ explore, enrolled }) => {
        this.courses = explore?.content ?? [];
        this.totalCourses = explore?.totalElements ?? 0;
        this.hasMore = (explore?.page ?? 0) + 1 < (explore?.totalPages ?? 0);
        this.enrolledCourseIds = new Set((enrolled || []).map(c => c.id));
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.courses = [];
        this.totalCourses = 0;
        this.hasMore = false;
        this.loading = false;
        this.errorMessage = 'Could not load course offerings. Please check connection and try again.';
        this.cdr.markForCheck();
      }
    });
  }

  onSearchChange(value: string): void {
    this.searchSubject.next(value);
  }

  clearSearch(): void {
    this.searchQuery = '';
    this.searchSubject.next('');
  }

  /** W8-05: the price filter runs on the server, so changing it reloads the first page. */
  setFilter(filter: ExploreFilterKey): void {
    if (filter === this.activeFilter) return;
    this.activeFilter = filter;
    this.loadCatalog();
  }

  /** W8-05: appends the next server page. */
  showMore(): void {
    if (!this.hasMore || this.loadingMore) return;
    this.loadingMore = true;
    const q = this.searchQuery.trim();
    this.studentService.getCataloguePage({ search: q || undefined, price: this.priceFilter(), page: this.page + 1, size: PAGE_SIZE })
      .subscribe({
        next: (res) => {
          this.page = res.page;
          this.courses = [...this.courses, ...res.content];
          this.totalCourses = res.totalElements;
          this.hasMore = res.page + 1 < res.totalPages;
          this.loadingMore = false;
          this.cdr.markForCheck();
        },
        error: () => {
          this.loadingMore = false;
          this.notificationService.error(this.copy.loadMoreFailed);
          this.cdr.markForCheck();
        }
      });
  }

  /** Courses on screen (already filtered by the server). */
  get filteredCourses(): Course[] {
    return this.courses;
  }

  private priceFilter(): 'FREE' | 'PAID' | undefined {
    return this.activeFilter === 'ALL' ? undefined : this.activeFilter;
  }

  isEnrolled(courseId: number): boolean {
    return this.enrolledCourseIds.has(courseId);
  }

  onAction(course: Course, event: Event): void {
    event.stopPropagation();
    if (this.isEnrolled(course.id)) {
      this.router.navigate(['/student/courses', course.id]);
      return;
    }

    if (course.price && course.price > 0) {
      this.router.navigate(['/student/courses', course.id]);
    } else {
      this.enrollingId = course.id;
      this.studentService.enrollInCourse(course.id).subscribe({
        next: () => {
          this.notificationService.success('Enrolled! You now have full access.');
          this.enrolledCourseIds.add(course.id);
          this.enrollingId = null;
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.enrollingId = null;
          const msg = err?.error?.message || 'Could not enroll in this course.';
          this.notificationService.error(msg);
          this.router.navigate(['/student/courses', course.id]);
          this.cdr.markForCheck();
        }
      });
    }
  }
}
