import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { ExploreComponent } from './explore.component';
import { StudentService } from '../services/student.service';
import { NotificationService } from '@core/services/notification.service';
import { Course } from '@core/models/course.model';
import { LucideAngularModule, AlertTriangle, Search } from 'lucide-angular';

describe('ExploreComponent Standalone Course Catalogue (W3-10 / AUD-07)', () => {
  let component: ExploreComponent;
  let fixture: ComponentFixture<ExploreComponent>;
  let studentServiceSpy: {
    getCataloguePage: ReturnType<typeof vi.fn>;
    getEnrolledCourses: ReturnType<typeof vi.fn>;
    enrollInCourse: ReturnType<typeof vi.fn>;
  };
  let notificationServiceSpy: {
    success: ReturnType<typeof vi.fn>;
    error: ReturnType<typeof vi.fn>;
  };
  let router: Router;

  const mockExploreCourses: Course[] = [
    {
      id: 1,
      title: 'Distributed Systems Architecture',
      description: 'Consensus, replication, and fault tolerance',
      teacherId: 10,
      teacherName: 'Dr. Sarah Connor',
      department: 'Computer Science',
      thumbnail: '',
      status: 'LIVE',
      price: 0,
      lectureCount: 12,
    },
    {
      id: 2,
      title: 'Cloud Native Microservices',
      description: 'Production containerization and CI/CD',
      teacherId: 11,
      teacherName: 'Prof. Alan Turing',
      department: 'Informatics',
      thumbnail: '',
      status: 'LIVE',
      price: 1999,
      lectureCount: 20,
    }
  ];

  const mockEnrolledCourses: Course[] = [
    {
      id: 1,
      title: 'Distributed Systems Architecture',
      description: 'Consensus, replication, and fault tolerance',
      teacherId: 10,
      teacherName: 'Dr. Sarah Connor',
      department: 'Computer Science',
      thumbnail: '',
      status: 'LIVE',
      price: 0,
      progressPercent: 30,
      completed: false
    }
  ];

  beforeEach(async () => {
    studentServiceSpy = {
      // W8-05: the catalogue is a server page; price filtering happens on the server.
      getCataloguePage: vi.fn((filters: { price?: 'FREE' | 'PAID'; page?: number; size?: number }) => {
        const matching = mockExploreCourses.filter((c) =>
          filters.price === 'FREE' ? !c.price : filters.price === 'PAID' ? !!c.price : true);
        return of({ content: matching, page: filters.page ?? 0, size: filters.size ?? 24,
          totalElements: matching.length, totalPages: 1 });
      }),
      getEnrolledCourses: vi.fn().mockReturnValue(of(mockEnrolledCourses)),
      enrollInCourse: vi.fn().mockReturnValue(of({}))
    };

    notificationServiceSpy = {
      success: vi.fn(),
      error: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [
        ExploreComponent,
        LucideAngularModule.pick({ AlertTriangle, Search })
      ],
      providers: [
        provideRouter([]),
        { provide: StudentService, useValue: studentServiceSpy },
        { provide: NotificationService, useValue: notificationServiceSpy }
      ]
    }).compileComponents();

    router = TestBed.inject(Router);
    fixture = TestBed.createComponent(ExploreComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('renders catalogue shell with title, eyebrow and search input', () => {
    expect(component).toBeTruthy();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.eyebrow')?.textContent).toContain('Academic Course Catalogue');
    expect(compiled.querySelector('h1')?.textContent).toContain('Explore Courses');
    expect(compiled.querySelector('input[type="text"]')).toBeTruthy();
  });

  it('loads public catalogue and distinguishes enrolled courses with pill', () => {
    expect(studentServiceSpy.getCataloguePage).toHaveBeenCalledWith({ search: undefined, price: undefined, page: 0, size: 24 });
    expect(component.totalCourses).toBe(2);
    expect(studentServiceSpy.getEnrolledCourses).toHaveBeenCalled();
    expect(component.courses.length).toBe(2);

    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelectorAll('.explore-card').length).toBe(2);

    // Course 1 is enrolled
    expect(component.isEnrolled(1)).toBe(true);
    // Course 2 is not enrolled
    expect(component.isEnrolled(2)).toBe(false);

    expect(compiled.querySelector('.pill--enrolled')?.textContent).toContain('Enrolled');
  });

  it('filters by pricing tab on the server (W8-05)', () => {
    component.setFilter('FREE');
    expect(studentServiceSpy.getCataloguePage).toHaveBeenLastCalledWith({ search: undefined, price: 'FREE', page: 0, size: 24 });
    expect(component.filteredCourses.map((c) => c.id)).toEqual([1]);

    component.setFilter('PAID');
    expect(studentServiceSpy.getCataloguePage).toHaveBeenLastCalledWith({ search: undefined, price: 'PAID', page: 0, size: 24 });
    expect(component.filteredCourses.map((c) => c.id)).toEqual([2]);

    component.setFilter('ALL');
    expect(component.filteredCourses.length).toBe(2);
  });

  it('shows more by appending the next server page (W8-05)', () => {
    studentServiceSpy.getCataloguePage.mockReturnValueOnce(of({ content: [mockExploreCourses[0]], page: 0, size: 1, totalElements: 2, totalPages: 2 }));
    component.loadCatalog();
    expect(component.hasMore).toBe(true);

    studentServiceSpy.getCataloguePage.mockReturnValueOnce(of({ content: [mockExploreCourses[1]], page: 1, size: 1, totalElements: 2, totalPages: 2 }));
    component.showMore();
    expect(studentServiceSpy.getCataloguePage).toHaveBeenLastCalledWith({ search: undefined, price: undefined, page: 1, size: 24 });
    expect(component.courses.map((c) => c.id)).toEqual([1, 2]);
    expect(component.hasMore).toBe(false);
  });

  it('navigates to course on already enrolled course action', () => {
    const navigateSpy = vi.spyOn(router, 'navigate');
    const event = new MouseEvent('click');

    component.onAction(mockExploreCourses[0], event);
    expect(navigateSpy).toHaveBeenCalledWith(['/student/courses', 1]);
  });

  it('enrolls student in free course and updates enrolled set', () => {
    const event = new MouseEvent('click');
    const freeUnenrolled: Course = { ...mockExploreCourses[0], id: 99 };

    component.onAction(freeUnenrolled, event);
    expect(studentServiceSpy.enrollInCourse).toHaveBeenCalledWith(99);
    expect(notificationServiceSpy.success).toHaveBeenCalledWith('Enrolled! You now have full access.');
    expect(component.isEnrolled(99)).toBe(true);
  });
});
