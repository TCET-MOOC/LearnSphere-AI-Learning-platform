import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { AiChatbotComponent } from './ai-chatbot.component';
import { ApiService } from '@core/services/api.service';
import { LectureContextService } from '@core/services/lecture-context.service';
import { AI_CHATBOT } from '@core/content/ai-chatbot.content';

/**
 * W8-03: the assistant is grounded on the lecture the student is watching (course + lesson ids
 * from the lecture context), shows the server's reply (including paused/refused/unavailable
 * replies), and never invents an answer when the request fails.
 */
describe('AiChatbotComponent (W8-03)', () => {
  let component: AiChatbotComponent;
  let api: { post: ReturnType<typeof vi.fn> };
  let context: LectureContextService;

  function setUp(fails = false) {
    api = {
      post: vi.fn(() => (fails ? throwError(() => new Error('503'))
        : of({ reply: 'Server reply', suggestions: ['Next?'], available: true, aiPowered: true, model: 'm', paused: false, refused: false }))),
    };
    TestBed.configureTestingModule({
      imports: [AiChatbotComponent],
      providers: [{ provide: ApiService, useValue: api }],
    }).overrideComponent(AiChatbotComponent, { set: { template: '', imports: [] } });
    context = TestBed.inject(LectureContextService);
    context.reset();
    component = TestBed.createComponent(AiChatbotComponent).componentInstance;
  }

  const lastBot = () => component.messages[component.messages.length - 1];

  it('greets and suggests without promising platform facts', () => {
    setUp();
    expect(component.messages[0].text).toBe(AI_CHATBOT.greeting);
    expect(component.suggestions).toEqual([...AI_CHATBOT.suggestions]);
    expect(AI_CHATBOT.greeting).not.toMatch(/points|attendance|credits/i);
  });

  it('sends the course and lesson being watched as grounding', () => {
    setUp();
    context.updateContext({ courseId: 7, contentId: 42, currentTimestamp: 12, activeCueText: 'relax each edge' });

    component.sendMessage('Why is this greedy?');

    expect(api.post).toHaveBeenCalledWith('/chatbot/ask', {
      message: 'Why is this greedy?', courseId: 7, contentId: 42, currentTimestamp: 12, activeCueText: 'relax each edge',
    });
    expect(lastBot().text).toBe('Server reply');
    expect(component.suggestions).toEqual(['Next?']);
  });

  it('sends only the message outside a lecture', () => {
    setUp();
    component.sendMessage('Explain heaps');
    expect(api.post).toHaveBeenCalledWith('/chatbot/ask', { message: 'Explain heaps' });
  });

  it('says the assistant is unavailable when the request fails', () => {
    setUp(true);
    component.sendMessage('Explain heaps');
    expect(lastBot().text).toBe(AI_CHATBOT.unavailable);
    expect(component.loading).toBe(false);
  });
});
