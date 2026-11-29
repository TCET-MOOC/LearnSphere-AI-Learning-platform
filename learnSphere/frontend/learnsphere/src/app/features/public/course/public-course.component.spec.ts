import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { LucideAngularModule, Menu, X } from 'lucide-angular';
import { PublicCourseComponent } from './public-course.component';
import { PublicCourseService } from '@core/services/public-course.service';
import { AuthService } from '@core/auth/auth.service';
import { PUBLIC_COURSE } from '@core/content/public-course.content';
import { PublicCourse, CourseOutline } from '@core/models/public-course.model';

/**
 * W8-14 (spec §11.1 SCR-12 public state; A-29; AC-25, AC-28): a signed-out visitor sees the
 * overview, outline, instructor card and reviews of a LIVE course; sections with no entries are
 * hidden; only the preview item can be played; Enrol/Buy go to login and come back here; a
 * signed-in student is sent to their existing course page.
 */
describe('PublicCourseComponent (W8-14)', () => {
  const COURSE: PublicCourse = {
    id: 5, title: 'Graph Algorithms', description: 'Shortest paths.', teacherId: 9, teacherName: 'Ada Rao',
    department: 'Computer Science', thumbnail: '', status: 'LIVE', price: 499,
    subtitle: 'From BFS to Dijkstra', level: 'INTERMEDIATE', language: 'en',
    learningOutcomes: ['Implement Dijkstra', 'Prove the greedy choice'], requirements: [], targetAudience: ['Second-year students'],
    previewContentId: 71, updatedAt: '2026-11-20T10:00:00',
    stats: { enrolledCount: 120, totalVideoSeconds: 5400, itemCount: 12, ratingAverage: 4.6, ratingCount: 18 },
    instructor: { id: 9, name: 'Ada Rao', avatarUrl: null, headline: 'Algorithms lecturer' },
  };
  const OUTLINE: CourseOutline = {
    courseId: 5,
    modules: [{ moduleId: 1, title: 'Week 1', position: 1, items: [
      { contentId: 71, title: 'Why shortest paths', type: 'VIDEO', durationSeconds: 420, position: 1, isPreview: true },
      { contentId: 72, title: 'Relaxation', type: 'VIDEO', durationSeconds: 600, position: 2, isPreview: false },
    ] }],
  };

  let api: Record<string, ReturnType<typeof vi.fn>>;
  let router: Router;

  async function render(opts: { signedInRole?: string; course?: unknown; fail?: boolean } = {}) {
    api = {
      getCourse: vi.fn(() => (opts.fail ? throwError(() => ({ status: 404 })) : of(opts.course ?? COURSE))),
      getOutline: vi.fn(() => of(OUTLINE)),
      getInstructor: vi.fn(() => of({ id: 9, name: 'Ada Rao', avatarUrl: null, headline: 'Algorithms lecturer',
        bio: 'Teaches graphs.', department: 'CS', college: 'TCET', stats: { liveCourses: 2, studentsTaught: 200, ratingAverage: 4.5, ratingCount: 30 }, courses: [] })),
      getReviews: vi.fn(() => of([{ courseId: 5, rating: 5, message: 'Clear and rigorous', userName: 'R. K.' }])),
      getPlayback: vi.fn(() => of({ contentId: 71, sourceType: 'YOUTUBE', embedUrl: 'https://www.youtube-nocookie.com/embed/abc' })),
    };
    TestBed.configureTestingModule({
      imports: [PublicCourseComponent, LucideAngularModule.pick({ Menu, X })],
      providers: [
        provideRouter([]),
        { provide: PublicCourseService, useValue: api },
        { provide: AuthService, useValue: { isAuthenticated: !!opts.signedInRole, currentUser: opts.signedInRole ? { role: opts.signedInRole } : null } },
        { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap({ id: '5' })) } },
      ],
    });
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(PublicCourseComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, el: fixture.nativeElement as HTMLElement, component: fixture.componentInstance };
  }

  it('shows the overview, stats, outline, instructor and reviews to a signed-out visitor', async () => {
    const { el } = await render();
    const text = el.textContent ?? '';

    expect(el.querySelector('h1')?.textContent).toContain('Graph Algorithms');
    expect(text).toContain('From BFS to Dijkstra');
    expect(text).toContain(PUBLIC_COURSE.levels.INTERMEDIATE);
    expect(text).toContain('4.6');
    expect(text).toContain('120');
    expect(text).toContain('1h 30m');
    expect(text).toContain('Implement Dijkstra');
    expect(text).toContain('Second-year students');
    expect(text).toContain('Week 1');
    expect(text).toContain('Relaxation');
    expect(text).toContain('Algorithms lecturer');
    expect(text).toContain('Clear and rigorous');
    expect((el.querySelector('a.instructor-link') as HTMLAnchorElement).getAttribute('href')).toBe('/instructors/9');
  });

  it('hides sections with no entries and the rating when there are no reviews', async () => {
    const { el } = await render({ course: { ...COURSE, learningOutcomes: [], targetAudience: [],
      stats: { ...COURSE.stats, ratingAverage: null, ratingCount: 0 } } });
    const text = el.textContent ?? '';

    expect(text).not.toContain(PUBLIC_COURSE.sections.learn);
    expect(text).not.toContain(PUBLIC_COURSE.sections.requirements);
    expect(text).not.toContain(PUBLIC_COURSE.sections.audience);
    expect(el.querySelector('.course-rating')).toBeNull();
  });

  it('lets only the preview item play', async () => {
    const { el, fixture } = await render();
    const buttons = el.querySelectorAll('button.preview-btn');
    expect(buttons.length).toBe(1);

    (buttons[0] as HTMLButtonElement).click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(api['getPlayback']).toHaveBeenCalledWith(71);
    expect(el.querySelector('iframe.preview-frame')?.getAttribute('src')).toContain('youtube-nocookie.com/embed/abc');
  });

  it('sends Enrol to login and back to this page', async () => {
    const { el } = await render();
    (el.querySelector('button.enrol-btn') as HTMLButtonElement).click();
    expect(router.navigate).toHaveBeenCalledWith(['/login'], { queryParams: { redirectTo: '/courses/5' } });
  });

  it('sends a signed-in student to their course page', async () => {
    await render({ signedInRole: 'STUDENT' });
    expect(router.navigateByUrl).toHaveBeenCalledWith('/student/courses/5', { replaceUrl: true });
    expect(api['getCourse']).not.toHaveBeenCalled();
  });

  it('shows a not-found state for a course that is not public', async () => {
    const { el } = await render({ fail: true });
    expect(el.textContent).toContain(PUBLIC_COURSE.notFound);
  });
});
