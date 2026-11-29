import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { DashboardComponent as AdminDashboardComponent } from './dashboard.component';
import { ApiService } from '@core/services/api.service';
import { NotificationService } from '@core/services/notification.service';
import { AdminService } from '../services/admin.service';
import { ReportsService } from '../services/reports.service';
import { RevenueService } from '../services/revenue.service';
import { PayoutService } from '../services/payout.service';
import { LeaderboardService } from '../../student/services/leaderboard.service';

/** W8-05: pending approvals come from one small `GET /courses` page; the count is the server total. */
describe('AdminDashboardComponent pending courses (W8-05)', () => {
  it('shows five pending courses and the server total', () => {
    const api = { get: vi.fn(() => of({ content: [{ id: 1, title: 'A' }, { id: 2, title: 'B' }], page: 0, size: 5, totalElements: 9, totalPages: 2 })) };
    TestBed.configureTestingModule({
      imports: [AdminDashboardComponent],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: NotificationService, useValue: {} },
        { provide: AdminService, useValue: {} },
        { provide: ReportsService, useValue: {} },
        { provide: RevenueService, useValue: {} },
        { provide: PayoutService, useValue: {} },
        { provide: LeaderboardService, useValue: {} },
        { provide: Router, useValue: { navigate: vi.fn() } },
      ],
    }).overrideComponent(AdminDashboardComponent, { set: { template: '', imports: [] } });
    const component = TestBed.createComponent(AdminDashboardComponent).componentInstance;

    component.loadPendingCourses();

    expect(api.get).toHaveBeenCalledWith('/courses', { params: { status: 'PENDING', size: '5' } });
    expect(component.courseApprovals.map((c) => c.id)).toEqual([1, 2]);
    expect(component.kpiCards[2].sub).toBe('9 pending review');
  });
});
