import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { UploadComponent } from './upload.component';
import { ApiService } from '@core/services/api.service';
import { NotificationService } from '@core/services/notification.service';
import { TEACHER_UPLOAD_AI } from '@core/content/teacher-upload.content';

/**
 * W8-01: `POST /ai/extract-questions` returns validated MCQs in question shape (`body`, `options`,
 * `correctIndex`) and, when the model is unavailable, an empty result with `available: false`.
 * The upload screen shows the server's questions and says when AI is unavailable; it never
 * substitutes invented questions.
 */
describe('UploadComponent AI extraction (W8-01)', () => {
  let component: UploadComponent;
  let api: { post: ReturnType<typeof vi.fn> };
  let notify: { success: ReturnType<typeof vi.fn>; info: ReturnType<typeof vi.fn>; error: ReturnType<typeof vi.fn> };

  function setUp(response: unknown) {
    api = { post: vi.fn(() => of(response)) };
    notify = { success: vi.fn(), info: vi.fn(), error: vi.fn() };
    TestBed.configureTestingModule({
      imports: [UploadComponent],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: NotificationService, useValue: notify },
      ],
    }).overrideComponent(UploadComponent, { set: { template: '', imports: [] } });
    component = TestBed.createComponent(UploadComponent).componentInstance;
    component.lectureNotesInput = 'Dijkstra uses a heap.';
  }

  it('maps the server question shape', () => {
    setUp({
      questions: [{ body: 'Which structure backs Dijkstra?', questionType: 'MCQ', options: ['Heap', 'Stack'],
        correctIndex: 0, correctAnswer: 'Heap', explanation: 'Because.' }],
      available: true, aiPowered: true, model: 'm', rejected: 0, saved: false,
    });

    component.extractQuestions();

    expect(api.post).toHaveBeenCalledWith('/ai/extract-questions', { transcript: 'Dijkstra uses a heap.', count: 3 });
    expect(component.extractedQuestions).toHaveLength(1);
    expect(component.extractedQuestions[0]).toMatchObject({
      question: 'Which structure backs Dijkstra?', options: ['Heap', 'Stack'], correctIndex: 0, explanation: 'Because.',
    });
    expect(component.extractingAi).toBe(false);
  });

  it('says AI is unavailable and shows no questions when the server returns none', () => {
    setUp({ questions: [], available: false, aiPowered: false, model: null, rejected: 0, saved: false });

    component.extractQuestions();

    expect(component.extractedQuestions).toEqual([]);
    expect(notify.info).toHaveBeenCalledWith(TEACHER_UPLOAD_AI.unavailable);
    expect(notify.success).not.toHaveBeenCalled();
  });

  it('does not invent questions when the request fails', () => {
    setUp(null);
    api.post.mockReturnValue(throwError(() => new Error('503')));

    component.extractQuestions();

    expect(component.extractedQuestions).toEqual([]);
    expect(component.extractingAi).toBe(false);
    expect(notify.info).toHaveBeenCalledWith(TEACHER_UPLOAD_AI.unavailable);
    expect(notify.success).not.toHaveBeenCalled();
  });

  it('says nothing usable came back when the model answered but every item was rejected', () => {
    setUp({ questions: [], available: true, aiPowered: true, model: 'm', rejected: 3, saved: false });

    component.extractQuestions();

    expect(component.extractedQuestions).toEqual([]);
    expect(notify.info).toHaveBeenCalledWith(TEACHER_UPLOAD_AI.noneUsable);
  });
});
