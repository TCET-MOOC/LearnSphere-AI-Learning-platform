import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { CoursesComponent } from './courses.component';
import { ApiService } from '@core/services/api.service';
import { NotificationService } from '@core/services/notification.service';

/** W8-05: `GET /courses` is a PageResponse; the admin course list reads its content (largest page). */
describe('Admin CoursesComponent catalogue page (W8-05)', () => {
  it('requests the largest page and lists its content', () => {
    const api = { get: vi.fn(() => of({ content: [{ id: 1, title: 'A', status: 'LIVE' }], page: 0, size: 100, totalElements: 1, totalPages: 1 })) };
    TestBed.configureTestingModule({
      imports: [CoursesComponent],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: NotificationService, useValue: { error: vi.fn(), success: vi.fn() } },
        { provide: MatDialog, useValue: { open: vi.fn() } },
        { provide: ActivatedRoute, useValue: { queryParamMap: of(new Map()), snapshot: { queryParamMap: new Map() } } },
      ],
    }).overrideComponent(CoursesComponent, { set: { template: '', imports: [] } });
    const component = TestBed.createComponent(CoursesComponent).componentInstance;

    component.load();

    expect(api.get).toHaveBeenCalledWith('/courses', { params: { size: '100' } });
    expect(component.allCourses.map((c) => c.id)).toEqual([1]);
  });
});
