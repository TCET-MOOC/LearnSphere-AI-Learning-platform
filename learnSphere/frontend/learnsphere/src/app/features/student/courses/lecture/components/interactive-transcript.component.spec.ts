import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { InteractiveTranscriptComponent } from './interactive-transcript.component';
import { ApiService } from '@core/services/api.service';
import { TRANSCRIPT_AI } from '@core/content/transcript-ai.content';

/**
 * W8-02: `POST /ai/summarize-transcript` returns the model's summary or `available: false`.
 * The player shows only what the server returned and says when AI is unavailable; it never fills
 * the summary or study notes with built-in content.
 */
describe('InteractiveTranscriptComponent AI summary (W8-02)', () => {
  let component: InteractiveTranscriptComponent;
  let api: { post: ReturnType<typeof vi.fn> };

  const OK = {
    available: true, aiPowered: true, model: 'm', summaryParagraph: 'Heaps order elements.',
    keyTakeaways: ['Heaps are trees', 'Insert is O(log n)'], formulaAndCode: ['O(log n)'],
  };
  const UNAVAILABLE = {
    available: false, aiPowered: false, model: null, summaryParagraph: null, keyTakeaways: [], formulaAndCode: [],
  };

  function setUp(response: unknown, fails = false) {
    api = { post: vi.fn(() => (fails ? throwError(() => new Error('503')) : of(response))) };
    TestBed.configureTestingModule({
      imports: [InteractiveTranscriptComponent],
      providers: [{ provide: ApiService, useValue: api }],
    }).overrideComponent(InteractiveTranscriptComponent, { set: { template: '', imports: [] } });
    component = TestBed.createComponent(InteractiveTranscriptComponent).componentInstance;
  }

  it('shows the server takeaways as the summary', () => {
    setUp(OK);
    component.summarizeTranscript();
    expect(component.summaryPoints).toEqual(['Heaps are trees', 'Insert is O(log n)']);
    expect(component.aiUnavailable).toBe(false);
    expect(component.loadingAi).toBe(false);
  });

  it('builds study notes only from server fields', () => {
    setUp(OK);
    component.generateNotes();
    expect(component.extractedNotes.formulas).toEqual(['O(log n)']);
    expect(component.extractedNotes.keyDefinitions).toEqual(['Heaps are trees', 'Insert is O(log n)']);
    expect(component.extractedNotes.codeSnippets).toEqual([]);
  });

  it.each([
    ['unavailable', UNAVAILABLE, false],
    ['request failure', null, true],
  ])('says AI is unavailable and invents nothing on %s', (_label, response, fails) => {
    setUp(response, fails as boolean);

    component.summarizeTranscript();
    expect(component.summaryPoints).toEqual([]);
    expect(component.aiUnavailable).toBe(true);
    expect(component.aiUnavailableText).toBe(TRANSCRIPT_AI.unavailable);

    component.generateNotes();
    expect(component.extractedNotes.formulas).toEqual([]);
    expect(component.extractedNotes.keyDefinitions).toEqual([]);
    expect(component.extractedNotes.codeSnippets).toEqual([]);
    expect(component.loadingAi).toBe(false);
  });
});
