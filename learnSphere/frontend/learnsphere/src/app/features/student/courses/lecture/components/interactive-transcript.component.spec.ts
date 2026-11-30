import { SimpleChange } from '@angular/core';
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
    component.contentId = 41; // W8-16: the summary is of a lesson's stored transcript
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

/**
 * W8-16 (A-05; BR-24; spec §6): the transcript panel shows the teacher's stored transcript from
 * `GET /contents/{id}/transcript` — no built-in lines — with a "no transcript yet" state, and the
 * summary is requested by `contentId` (the server reads the stored text after the enrolment check).
 */
describe('InteractiveTranscriptComponent stored transcript (W8-16)', () => {
  let component: InteractiveTranscriptComponent;
  let api: { get: ReturnType<typeof vi.fn>; post: ReturnType<typeof vi.fn> };

  function setUp(stored: unknown) {
    api = {
      get: vi.fn(() => of(stored)),
      post: vi.fn(() => of({ available: true, summaryParagraph: 'S', keyTakeaways: ['K'], formulaAndCode: [] })),
    };
    TestBed.configureTestingModule({
      imports: [InteractiveTranscriptComponent],
      providers: [{ provide: ApiService, useValue: api }],
    }).overrideComponent(InteractiveTranscriptComponent, { set: { template: '', imports: [] } });
    component = TestBed.createComponent(InteractiveTranscriptComponent).componentInstance;
    component.contentId = 41;
    component.ngOnChanges({ contentId: new SimpleChange(undefined, 41, true) });
  }

  const STORED = {
    contentId: 41, available: true, updatedAt: '2026-11-30T10:00:00',
    transcript: '[00:00] Welcome to heaps.\n\n[01:05] Insert sifts up.\nA heap is a complete tree.',
  };

  it('reads the stored transcript for the lesson and shows its lines, with [mm:ss] as seek points', () => {
    setUp(STORED);
    expect(api.get).toHaveBeenCalledWith('/contents/41/transcript');
    expect(component.transcriptState).toBe('ready');
    expect(component.transcriptLines.map((l) => [l.time, l.formattedTime, l.text, l.speaker])).toEqual([
      [0, '00:00', 'Welcome to heaps.', ''],
      [65, '01:05', 'Insert sifts up.', ''],
      [null, '', 'A heap is a complete tree.', ''],
    ]);
  });

  it('shows the empty state, not invented lines, when the teacher has not provided a transcript', () => {
    setUp({ contentId: 41, available: false, transcript: null, updatedAt: null });
    expect(component.transcriptState).toBe('empty');
    expect(component.transcriptLines).toEqual([]);
    expect(component.noTranscriptText).toBe(TRANSCRIPT_AI.noTranscript);
  });

  it('shows the empty state when the transcript cannot be loaded', () => {
    api = { get: vi.fn(() => throwError(() => ({ status: 404 }))), post: vi.fn() };
    TestBed.configureTestingModule({
      imports: [InteractiveTranscriptComponent],
      providers: [{ provide: ApiService, useValue: api }],
    }).overrideComponent(InteractiveTranscriptComponent, { set: { template: '', imports: [] } });
    component = TestBed.createComponent(InteractiveTranscriptComponent).componentInstance;
    component.contentId = 41;
    component.ngOnChanges({ contentId: new SimpleChange(undefined, 41, true) });
    expect(component.transcriptState).toBe('empty');
    expect(component.transcriptLines).toEqual([]);
  });

  it('asks for the summary by contentId and sends no transcript text', () => {
    setUp(STORED);
    component.setLanguage('hi');
    component.summarizeTranscript();
    expect(api.post).toHaveBeenCalledWith('/ai/summarize-transcript', { contentId: 41, language: 'Hindi' });
  });

  it('changing the language does not rewrite the transcript (no built-in translations)', () => {
    setUp(STORED);
    const before = component.transcriptLines.map((l) => l.text);
    component.setLanguage('es');
    expect(component.transcriptLines.map((l) => l.text)).toEqual(before);
    expect(api.get).toHaveBeenCalledTimes(1);
  });

  it('a line without a timestamp does not seek', () => {
    setUp(STORED);
    const seeks: number[] = [];
    component.seekTo.subscribe((t) => seeks.push(t));
    component.onLineClick(null);
    component.onLineClick(65);
    expect(seeks).toEqual([65]);
  });
});
