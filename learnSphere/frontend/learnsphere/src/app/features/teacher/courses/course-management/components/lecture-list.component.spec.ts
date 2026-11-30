import { TestBed } from '@angular/core/testing';
import { SimpleChange } from '@angular/core';
import { of } from 'rxjs';
import { LucideAngularModule, HelpCircle, Sparkles, Plus, Trash2, Check, X, BookOpen } from 'lucide-angular';
import { LectureListComponent } from './lecture-list.component';
import { TeacherService } from '../../../services/teacher.service';
import { UploadService } from '../../../services/upload.service';
import { TeacherAssessmentService } from '../../../services/assessment.service';
import { NotificationService } from '@core/services/notification.service';
import { TEACHER_COURSES_COURSE_MANAGEMENT_LECTURE_LIST_UI as UI } from '@core/content/teacher-courses-course-management-lecture-list.ui';

/**
 * W8-16 (A-05; BR-24; spec §6): the course editor has a per-lesson transcript editor that loads
 * `GET /contents/{id}/transcript` and saves `PUT /teacher/contents/{id}/transcript`; the lesson quiz's
 * AI tab can generate from that stored transcript by `contentId` (pasted notes stay possible).
 */
describe('LectureListComponent transcript editor (W8-16)', () => {
  const LECTURES = [
    { id: 1, courseId: 7, contentId: 41, title: 'Heaps', number: 1, videoUrl: '', duration: 600, isDownloadable: false, status: 'PUBLISHED' },
    { id: 2, courseId: 7, title: 'Legacy row', number: 2, videoUrl: '', duration: 0, isDownloadable: false, status: 'DRAFT' },
  ];

  let stored: Record<number, string>;
  let teacher: Record<string, ReturnType<typeof vi.fn>>;
  let assessments: Record<string, ReturnType<typeof vi.fn>>;
  let notify: Record<string, ReturnType<typeof vi.fn>>;

  async function render() {
    stored = { 41: 'Heaps keep the minimum at the root.' };
    teacher = {
      getLectures: vi.fn(() => of(LECTURES)),
      getTranscript: vi.fn((id: number) => of(stored[id]
        ? { contentId: id, available: true, transcript: stored[id], updatedAt: '2026-11-30T10:00:00' }
        : { contentId: id, available: false, transcript: null, updatedAt: null })),
      saveTranscript: vi.fn((id: number, text: string) => {
        stored[id] = text.trim();
        return of({ contentId: id, available: true, transcript: stored[id], updatedAt: '2026-11-30T11:00:00' });
      }),
    };
    assessments = {
      getTestsForLecture: vi.fn(() => of([])),
      extractAiQuestions: vi.fn(() => of({ questions: [] })),
      extractAiQuestionsForContent: vi.fn(() => of({ questions: [] })),
    };
    notify = { success: vi.fn(), error: vi.fn(), info: vi.fn() };
    TestBed.configureTestingModule({
      imports: [LectureListComponent, LucideAngularModule.pick({ HelpCircle, Sparkles, Plus, Trash2, Check, X, BookOpen })],
      providers: [
        { provide: TeacherService, useValue: teacher },
        { provide: UploadService, useValue: {} },
        { provide: TeacherAssessmentService, useValue: assessments },
        { provide: NotificationService, useValue: notify },
      ],
    });
    const fixture = TestBed.createComponent(LectureListComponent);
    fixture.componentInstance.courseId = 7;
    fixture.componentInstance.ngOnChanges({ courseId: new SimpleChange(undefined, 7, true) });
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, el: fixture.nativeElement as HTMLElement, component: fixture.componentInstance };
  }

  const buttons = (el: HTMLElement, text: string) =>
    Array.from(el.querySelectorAll('button')).filter((b) => b.textContent?.trim() === text);

  it('offers a Transcript action only on lessons that are course content', async () => {
    const { el } = await render();
    expect(buttons(el, UI.transcript).length).toBe(1);
  });

  it('opens the editor with the stored transcript and saves edits through the API', async () => {
    const { fixture, el } = await render();
    buttons(el, UI.transcript)[0].click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(teacher['getTranscript']).toHaveBeenCalledWith(41);
    const area = el.querySelector('textarea.transcript-input') as HTMLTextAreaElement;
    expect(area.value).toBe('Heaps keep the minimum at the root.');

    area.value = '[00:00] Heaps.\n[01:05] Insert sifts up.';
    area.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    buttons(el, UI.saveTranscript)[0].click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(teacher['saveTranscript']).toHaveBeenCalledWith(41, '[00:00] Heaps.\n[01:05] Insert sifts up.');
    expect(notify['success']).toHaveBeenCalledWith(UI.transcriptSaved);
    expect(el.querySelector('textarea.transcript-input')).toBeNull(); // closed after save

    // Re-opening reads the saved text back from the server.
    buttons(el, UI.transcript)[0].click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    expect((el.querySelector('textarea.transcript-input') as HTMLTextAreaElement).value)
      .toBe('[00:00] Heaps.\n[01:05] Insert sifts up.');
  });

  it('does not save an empty transcript', async () => {
    const { fixture, el } = await render();
    buttons(el, UI.transcript)[0].click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const area = el.querySelector('textarea.transcript-input') as HTMLTextAreaElement;
    area.value = '   ';
    area.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(buttons(el, UI.saveTranscript)[0].disabled).toBe(true);
    expect(teacher['saveTranscript']).not.toHaveBeenCalled();
  });

  it('generates the lesson quiz from the stored transcript by contentId, or from pasted notes when unticked', async () => {
    const { component } = await render();
    component.openQuizModal(LECTURES[0] as never);
    expect(component.useStoredTranscript).toBe(true);
    component.aiCount = 5;
    component.generateAiQuestions();
    expect(assessments['extractAiQuestionsForContent']).toHaveBeenCalledWith(41, 5);
    expect(assessments['extractAiQuestions']).not.toHaveBeenCalled();

    component.useStoredTranscript = false;
    component.aiPrompt = 'Pasted heap notes';
    component.generateAiQuestions();
    expect(assessments['extractAiQuestions']).toHaveBeenCalledWith('Pasted heap notes', 5);

    component.openQuizModal(LECTURES[1] as never);
    expect(component.useStoredTranscript).toBe(false); // no content id → pasted notes only
  });
});
