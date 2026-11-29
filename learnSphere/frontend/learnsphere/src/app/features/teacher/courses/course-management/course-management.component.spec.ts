import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { CourseManagementComponent } from './course-management.component';
import { ApiService } from '@core/services/api.service';
import { NotificationService } from '@core/services/notification.service';
import { TeacherService } from '../../services/teacher.service';
import { TEACHER_COURSE_IMPORT } from '@core/content/teacher-course-import.content';

/**
 * W8-04 (A-05): imported YouTube videos are saved through the canonical import
 * (`POST /teacher/youtube/import-playlist` with `courseId`), not the retired legacy
 * `bulk-lectures` route, and import errors show the server's problem+json `detail`.
 */
describe('CourseManagementComponent YouTube import (W8-04)', () => {
  let component: CourseManagementComponent;
  let api: { post: ReturnType<typeof vi.fn> };
  let notify: { success: ReturnType<typeof vi.fn>; error: ReturnType<typeof vi.fn>; info: ReturnType<typeof vi.fn> };

  function setUp(post: ReturnType<typeof vi.fn>) {
    api = { post };
    notify = { success: vi.fn(), error: vi.fn(), info: vi.fn() };
    TestBed.configureTestingModule({
      imports: [CourseManagementComponent],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: NotificationService, useValue: notify },
        { provide: TeacherService, useValue: {} },
        { provide: ActivatedRoute, useValue: { paramMap: of(new Map()), snapshot: { paramMap: new Map() } } },
        { provide: Router, useValue: { navigate: vi.fn() } },
      ],
    }).overrideComponent(CourseManagementComponent, { set: { template: '', imports: [] } });
    component = TestBed.createComponent(CourseManagementComponent).componentInstance;
    component.load = vi.fn();
    component.courseId = 7;
    component.playlistUrl = 'https://www.youtube.com/playlist?list=PLabc';
    component.importedLectures = [{ videoId: 'aaaaaaaaaaa', title: 'Intro' }] as any;
  }

  it('saves through the canonical import with the course id', () => {
    setUp(vi.fn(() => of({ importedContents: [{ contentId: 1 }], skippedVideoIds: ['bbbbbbbbbbb'] })));

    component.applyImportedLectures();

    expect(api.post).toHaveBeenCalledWith('/teacher/youtube/import-playlist',
      { playlistUrl: 'https://www.youtube.com/playlist?list=PLabc', courseId: 7 });
    expect(api.post).not.toHaveBeenCalledWith(expect.stringContaining('bulk-lectures'), expect.anything());
    expect(notify.success).toHaveBeenCalledWith(TEACHER_COURSE_IMPORT.saved(1, 1));
    expect(component.savingImported).toBe(false);
  });

  it('shows the server problem detail when saving fails', () => {
    setUp(vi.fn(() => throwError(() => ({ error: { code: 'QUOTA_EXCEEDED', detail: 'The YouTube quota is used up for now.' } }))));

    component.applyImportedLectures();

    expect(notify.error).toHaveBeenCalledWith('The YouTube quota is used up for now.');
  });

  it('offers the course videos as preview options (W8-14)', () => {
    setUp(vi.fn());
    const get = vi.fn((url: string) => {
      if (url === '/courses/7/modules') return of([{ moduleId: 1 }, { moduleId: 2 }]);
      if (url === '/modules/1/contents') return of([{ contentId: 71, title: 'Intro', contentType: 'VIDEO' }, { contentId: 72, title: 'Notes', contentType: 'PDF' }]);
      return of([{ contentId: 73, title: 'Deep dive', contentType: 'VIDEO' }]);
    });
    (component as unknown as { apiService: { get: typeof get } }).apiService.get = get;

    component.loadPreviewOptions();

    expect(component.previewOptions).toEqual([{ contentId: 71, title: 'Intro' }, { contentId: 73, title: 'Deep dive' }]);
  });

  it('shows the server problem detail when the preview fails', () => {
    setUp(vi.fn(() => throwError(() => ({ error: { code: 'UNPROCESSABLE', detail: 'No public videos were found.' } }))));

    component.fetchPlaylist();

    expect(notify.error).toHaveBeenCalledWith('No public videos were found.');
  });
});
