import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { BookOpen, LucideAngularModule, Menu, Star, Users, X } from 'lucide-angular';
import { InstructorProfileComponent } from './instructor-profile.component';
import { PublicCourseService } from '@core/services/public-course.service';
import { INSTRUCTOR_PROFILE } from '@core/content/instructor-profile.content';
import { InstructorProfile } from '@core/models/public-course.model';

/**
 * W8-15 (spec §11.2 SCR-62; A-29; AC-26): a signed-out visitor opens /instructors/:id and sees
 * the teacher's public fields, server aggregates and LIVE course cards that open the public
 * course page. Every ineligible teacher answers the same 404, shown as one not-found state.
 */
describe('InstructorProfileComponent (W8-15)', () => {
  const PROFILE: InstructorProfile = {
    id: 9, name: 'Ada Rao', avatarUrl: null, headline: 'Algorithms lecturer',
    bio: 'Teaches graphs and proofs.', department: 'Computer Science', college: 'TCET',
    stats: { liveCourses: 2, studentsTaught: 1250, ratingAverage: 4.6, ratingCount: 31 },
    courses: [
      { id: 5, title: 'Graph Algorithms', subtitle: 'From BFS to Dijkstra', thumbnail: null, level: 'INTERMEDIATE', price: 499, department: 'Computer Science' },
      { id: 6, title: 'Discrete Maths', subtitle: null, thumbnail: null, level: null, price: 0, department: null },
    ],
  };

  let getInstructor: ReturnType<typeof vi.fn>;

  async function render(response: unknown = of(PROFILE)) {
    getInstructor = vi.fn(() => response);
    TestBed.configureTestingModule({
      imports: [InstructorProfileComponent, LucideAngularModule.pick({ Menu, X, BookOpen, Users, Star })],
      providers: [
        provideRouter([]),
        { provide: PublicCourseService, useValue: { getInstructor } },
        { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap({ id: '9' })) } },
      ],
    });
    const fixture = TestBed.createComponent(InstructorProfileComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  it('reads the profile for the id in the route', async () => {
    await render();
    expect(getInstructor).toHaveBeenCalledWith(9);
  });

  it('shows the public fields: name, headline, bio, college and department', async () => {
    const { el } = await render();
    expect(el.querySelector('h1')?.textContent).toContain('Ada Rao');
    const text = el.textContent ?? '';
    expect(text).toContain('Algorithms lecturer');
    expect(text).toContain('Teaches graphs and proofs.');
    expect(text).toContain('TCET');
    expect(text).toContain('Computer Science');
    expect(el.querySelector('app-public-header')).not.toBeNull();
  });

  it('shows the server aggregates as stat cards', async () => {
    const { el } = await render();
    const cards = Array.from(el.querySelectorAll('app-stat-card')).map(
      (c) => `${c.querySelector('.stat-card__value')?.textContent?.trim()} ${c.querySelector('.stat-card__label')?.textContent?.trim()}`,
    );
    expect(cards).toEqual([
      `2 ${INSTRUCTOR_PROFILE.stats.liveCourses}`,
      `1,250 ${INSTRUCTOR_PROFILE.stats.students}`,
      `4.6 ${INSTRUCTOR_PROFILE.stats.rating(31)}`,
    ]);
  });

  it('leaves the rating card out when nobody has reviewed yet', async () => {
    const { el } = await render(of({ ...PROFILE, stats: { ...PROFILE.stats, ratingAverage: null, ratingCount: 0 } }));
    expect(el.querySelectorAll('app-stat-card').length).toBe(2);
  });

  it('lists the LIVE courses as cards that open the public course page', async () => {
    const { el } = await render();
    const links = Array.from(el.querySelectorAll<HTMLAnchorElement>('a.course-card'));
    expect(links.map((a) => a.getAttribute('href'))).toEqual(['/courses/5', '/courses/6']);
    expect(links[0].textContent).toContain('Graph Algorithms');
    expect(links[0].textContent).toContain('From BFS to Dijkstra');
    expect(links[0].textContent).toContain('₹499');
    expect(links[1].textContent).toContain(INSTRUCTOR_PROFILE.free);
  });

  it('hides headline, bio and college lines the teacher has not filled in', async () => {
    const { el } = await render(of({ ...PROFILE, headline: null, bio: null, college: null, department: null }));
    expect(el.querySelector('.profile-headline')).toBeNull();
    expect(el.querySelector('.profile-bio')).toBeNull();
    expect(el.querySelector('.profile-affiliation')).toBeNull();
  });

  it('shows one not-found state for the unknown-id 404 (non-teacher, inactive, no LIVE course)', async () => {
    const { el } = await render(throwError(() => ({ status: 404 })));
    expect(el.querySelector('h1')?.textContent).toContain(INSTRUCTOR_PROFILE.notFound);
    expect(el.querySelector('app-stat-card')).toBeNull();
    expect(el.querySelector('a.course-card')).toBeNull();
    expect(el.querySelector('a[href="/"]')).not.toBeNull();
  });

  it('shows the loading note until the profile arrives', async () => {
    const { el } = await render(new (await import('rxjs')).Subject());
    expect(el.textContent).toContain(INSTRUCTOR_PROFILE.loading);
  });
});
