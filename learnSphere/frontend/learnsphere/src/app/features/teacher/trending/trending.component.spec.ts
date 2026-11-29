import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { LucideAngularModule, BookOpen, Flame, Users, Trophy } from 'lucide-angular';
import { TrendingComponent } from './trending.component';
import { TeacherService, TrendingCourse } from '../services/teacher.service';
import { AuthService } from '@core/auth/auth.service';
import { NotificationService } from '@core/services/notification.service';
import { TEACHER_TRENDING } from '@core/content/teacher-trending.content';

/**
 * W8-06: the trending screen labels its ranking signal truthfully (new enrolments, last 30 days)
 * and its ratings card shows each course's real rating (or none) instead of invented reviews.
 */
describe('TrendingComponent (W8-06)', () => {
  async function render(rows: TrendingCourse[]): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      imports: [TrendingComponent, LucideAngularModule.pick({ BookOpen, Flame, Users, Trophy })],
      providers: [
        { provide: TeacherService, useValue: { getTrendingCourses: vi.fn(() => of(rows)) } },
        { provide: AuthService, useValue: { currentUser: { id: 1 } } },
        { provide: NotificationService, useValue: { error: vi.fn() } },
      ],
    });
    const fixture = TestBed.createComponent(TrendingComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const row = (id: number, title: string, averageRating: number | null, ratingCount: number): TrendingCourse => ({
    id, title, thumbnail: null, teacherName: 'T', teacherId: id, department: 'CS', enrolledCount: 10,
    recentEnrolments: 3, recentCompletions: 1, averageRating, ratingCount, rank: id,
    rankedBy: 'RECENT_ENROLMENTS_30D', windowDays: 30,
  });

  it('names the 30-day enrolment signal and does not claim real-time or most-enrolled', async () => {
    const text = (await render([])).textContent ?? '';

    expect(text).toContain(TEACHER_TRENDING.rankedBy);
    expect(text).toContain(TEACHER_TRENDING.subtitle);
    expect(text).toContain(TEACHER_TRENDING.topCourseSub);
    expect(text).toContain(TEACHER_TRENDING.listSubtitle);
    expect(text).not.toMatch(/real-time|most enrolled course|active enrollments|highest student engagement|live ranking/i);
  });

  it('shows the real rating of each trending course, or none, and no invented reviews', async () => {
    const panel = (await render([row(1, 'Applied ML', 4.6, 5), row(2, 'Cloud Basics', null, 0)]))
      .querySelector('.sentiment-card') as HTMLElement;

    expect(panel.textContent).toContain(TEACHER_TRENDING.ratingsTitle);
    expect(panel.textContent).toContain(TEACHER_TRENDING.ratingValue(4.6, 5));
    expect(panel.textContent).toContain(TEACHER_TRENDING.noRatings);
    expect(panel.textContent).not.toMatch(/Priya|VJTI|97%|Engineering Mathematics|Recent Student Reviews/);
    expect((panel.querySelector('.bar-fill') as HTMLElement).style.width).toBe('92%');
  });
});
