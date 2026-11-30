import { ActivateDirective } from '@shared/directives/activate.directive';
import { DialogDirective } from '@shared/directives/dialog.directive';
import { 
  Component, 
  Input, 
  Output, 
  EventEmitter, 
  OnChanges, 
  SimpleChanges, 
  ViewChild, 
  ElementRef, 
  ChangeDetectorRef 
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { 
  LucideAngularModule, 
  Search, 
  Sparkles, 
  FileText, 
  Download, 
  MoreVertical, 
  Clock, 
  Check, 
  Copy, 
  X, 
  BookOpen, 
  Code,
  Globe,
  Languages
} from 'lucide-angular';
import { ApiService } from '@core/services/api.service';
import { TRANSCRIPT_AI } from '@core/content/transcript-ai.content';

/** `GET /contents/{id}/transcript` (W8-04). */
interface StoredTranscriptResponse {
  contentId: number;
  available: boolean;
  transcript: string | null;
  updatedAt: string | null;
}

/** `POST /ai/summarize-transcript` response (W8-02). */
interface TranscriptSummaryResponse {
  available: boolean;
  summaryParagraph: string | null;
  keyTakeaways: string[];
  formulaAndCode: string[];
}

export interface TranscriptLine {
  id: number;
  /** Seconds from a leading `[mm:ss]` in the teacher's text; null when the line has none (W8-16). */
  time: number | null;
  formattedTime: string;
  speaker: string;
  text: string;
}

export type SupportedLanguage = 'en' | 'hinglish' | 'hi' | 'es' | 'mr' | 'fr' | 'de';

export interface LanguageOption {
  code: SupportedLanguage;
  label: string;
  nativeLabel: string;
}

@Component({
  selector: 'app-interactive-transcript',
  standalone: true,
  imports: [DialogDirective, ActivateDirective, CommonModule, FormsModule, LucideAngularModule],
  templateUrl: './interactive-transcript.component.html',
  styleUrls: ['./interactive-transcript.component.scss']
})
export class InteractiveTranscriptComponent implements OnChanges {
  @Input() lectureId!: number;
  /** W8-16: the lesson's CourseContent id; its stored transcript is shown and summarized. */
  @Input() contentId: number | null | undefined = null;
  @Input() currentTime = 0;
  @Input() duration = 0;
  @Input() videoTitle = '';
  @Input() selectedLanguage: SupportedLanguage = 'en';

  @Output() seekTo = new EventEmitter<number>();
  @Output() languageChange = new EventEmitter<SupportedLanguage>();

  @ViewChild('scrollContainer') scrollContainer!: ElementRef<HTMLDivElement>;

  searchQuery = '';
  autoScroll = true;
  showAiMenu = false;
  showLanguageMenu = false;
  showSummaryModal = false;
  showNotesDrawer = false;
  activeView: 'transcript' | 'summary' | 'notes' = 'transcript';
  copied = false;
  loadingAi = false;
  /** W8-02: the server said AI is unavailable (or the request failed); nothing is invented. */
  aiUnavailable = false;
  readonly aiUnavailableText = TRANSCRIPT_AI.unavailable;
  readonly noTranscriptText = TRANSCRIPT_AI.noTranscript;
  readonly loadingText = TRANSCRIPT_AI.loading;
  readonly summaryLanguageTitle = TRANSCRIPT_AI.summaryLanguageTitle;
  readonly searchPlaceholder = TRANSCRIPT_AI.searchPlaceholder;
  /** W8-16: loading → ready (teacher text) or empty (none stored, or it could not be read). */
  transcriptState: 'loading' | 'ready' | 'empty' = 'empty';

  availableLanguages: LanguageOption[] = [
    { code: 'en', label: 'English', nativeLabel: 'English (US)' },
    { code: 'hinglish', label: 'Hinglish', nativeLabel: 'Hindi + English' },
    { code: 'hi', label: 'Hindi', nativeLabel: 'हिन्दी' },
    { code: 'mr', label: 'Marathi', nativeLabel: 'मराठी' },
    { code: 'es', label: 'Spanish', nativeLabel: 'Español' },
    { code: 'fr', label: 'French', nativeLabel: 'Français' },
    { code: 'de', label: 'German', nativeLabel: 'Deutsch' }
  ];

  transcriptLines: TranscriptLine[] = [];
  activeLineId: number | null = null;

  summaryPoints: string[] = [];
  extractedNotes = {
    title: '',
    keyDefinitions: [] as string[],
    formulas: [] as string[],
    codeSnippets: [] as string[],
    coreConcepts: [] as string[]
  };

  constructor(private cdr: ChangeDetectorRef, private apiService: ApiService) {}

  switchView(view: 'transcript' | 'summary' | 'notes'): void {
    this.activeView = view;
    this.cdr.markForCheck();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['contentId']) {
      this.loadTranscript();
    }
    if (changes['currentTime']) {
      this.updateActiveLine();
    }
  }

  setLanguage(lang: SupportedLanguage): void {
    this.selectedLanguage = lang;
    this.showLanguageMenu = false;
    // W8-16: the language picks the AI summary's language; the transcript is the teacher's text.
    this.languageChange.emit(lang);
    this.cdr.markForCheck();
  }

  get currentLanguageLabel(): string {
    const found = this.availableLanguages.find(l => l.code === this.selectedLanguage);
    return found ? found.label : 'English';
  }

  /** W8-16: the teacher's stored transcript (`GET /contents/{id}/transcript`); nothing is built in. */
  private loadTranscript(): void {
    this.transcriptLines = [];
    this.activeLineId = null;
    if (!this.contentId) {
      this.transcriptState = 'empty';
      this.cdr.markForCheck();
      return;
    }
    this.transcriptState = 'loading';
    const requested = this.contentId;
    this.apiService.get<StoredTranscriptResponse>(`/contents/${requested}/transcript`).subscribe({
      next: (res) => {
        if (requested !== this.contentId) return;
        this.transcriptLines = res?.available && res.transcript ? InteractiveTranscriptComponent.toLines(res.transcript) : [];
        this.transcriptState = this.transcriptLines.length > 0 ? 'ready' : 'empty';
        this.cdr.markForCheck();
      },
      error: () => {
        if (requested !== this.contentId) return;
        this.transcriptState = 'empty';
        this.cdr.markForCheck();
      },
    });
  }

  /** One line per non-blank line of text; a leading `[mm:ss]` / `[h:mm:ss]` becomes the seek time. */
  static toLines(text: string): TranscriptLine[] {
    const stamp = /^\[(?:(\d{1,2}):)?(\d{1,2}):(\d{2})\]\s*(.*)$/;
    return text.split(/\r?\n/).map((l) => l.trim()).filter(Boolean).map((raw, i) => {
      const m = raw.match(stamp);
      if (!m) return { id: i + 1, time: null, formattedTime: '', speaker: '', text: raw };
      const seconds = Number(m[1] ?? 0) * 3600 + Number(m[2]) * 60 + Number(m[3]);
      return { id: i + 1, time: seconds, formattedTime: m[1] ? `${m[1]}:${m[2].padStart(2, '0')}:${m[3]}` : `${m[2].padStart(2, '0')}:${m[3]}`, speaker: '', text: m[4] };
    });
  }

  get filteredLines(): TranscriptLine[] {
    if (!this.searchQuery.trim()) return this.transcriptLines;
    const q = this.searchQuery.toLowerCase();
    return this.transcriptLines.filter(line => 
      line.text.toLowerCase().includes(q) || line.formattedTime.includes(q)
    );
  }

  private updateActiveLine(): void {
    if (this.transcriptLines.length === 0) return;
    
    const timed = this.transcriptLines.filter((l): l is TranscriptLine & { time: number } => l.time !== null);
    let active: TranscriptLine | null = null;
    for (let i = 0; i < timed.length; i++) {
      const line = timed[i];
      const nextLine = timed[i + 1];
      if (this.currentTime >= line.time && (!nextLine || this.currentTime < nextLine.time)) {
        active = line;
        break;
      }
    }

    if (active && active.id !== this.activeLineId) {
      this.activeLineId = active.id;
      if (this.autoScroll) {
        this.scrollToActiveLine(active.id);
      }
      this.cdr.markForCheck();
    }
  }

  private scrollToActiveLine(id: number): void {
    setTimeout(() => {
      const container = this.scrollContainer?.nativeElement;
      const el = document.getElementById(`transcript-line-${id}`);
      if (el && container) {
        const containerRect = container.getBoundingClientRect();
        const elRect = el.getBoundingClientRect();
        const relativeTop = elRect.top - containerRect.top;
        const targetScrollTop = container.scrollTop + relativeTop - (container.clientHeight / 2) + (el.clientHeight / 2);
        
        container.scrollTo({
          top: Math.max(0, targetScrollTop),
          behavior: 'smooth'
        });
      }
    }, 50);
  }

  onLineClick(time: number | null): void {
    if (time === null) return; // W8-16: an untimed line is text only
    this.seekTo.emit(time);
  }

  toggleAutoScroll(): void {
    this.autoScroll = !this.autoScroll;
  }

  toggleAiMenu(event: MouseEvent): void {
    event.stopPropagation();
    this.showAiMenu = !this.showAiMenu;
    if (this.showAiMenu) this.showLanguageMenu = false;
  }

  toggleLanguageMenu(event: MouseEvent): void {
    event.stopPropagation();
    this.showLanguageMenu = !this.showLanguageMenu;
    if (this.showLanguageMenu) this.showAiMenu = false;
  }

  // --- AI Actions ---

  summarizeTranscript(asModal = false): void {
    this.showAiMenu = false;
    this.activeView = 'summary';
    this.requestSummary((res) => {
      this.summaryPoints = res.keyTakeaways.length > 0 ? res.keyTakeaways
        : res.summaryParagraph ? [res.summaryParagraph] : [];
      if (asModal) this.showSummaryModal = true;
    });
  }

  generateNotes(asModal = false): void {
    this.showAiMenu = false;
    this.activeView = 'notes';
    this.requestSummary((res) => {
      // W8-02: notes come only from the server; nothing is filled in locally.
      this.extractedNotes = {
        title: this.videoTitle || 'Lecture Study Notes',
        keyDefinitions: res.keyTakeaways,
        formulas: res.formulaAndCode,
        codeSnippets: [],
        coreConcepts: res.keyTakeaways
      };
      if (asModal) this.showNotesDrawer = true;
    });
  }

  /** W8-02: one call to `/ai/summarize-transcript`; `available: false` or an error shows the unavailable state. */
  private requestSummary(apply: (res: TranscriptSummaryResponse) => void): void {
    this.loadingAi = true;
    this.aiUnavailable = false;
    const unavailable = () => {
      this.aiUnavailable = true;
      apply({ available: false, summaryParagraph: null, keyTakeaways: [], formulaAndCode: [] });
    };
    const done = () => {
      this.loadingAi = false;
      this.cdr.markForCheck();
    };

    if (!this.contentId) {
      unavailable();
      done();
      return;
    }
    // W8-16: the server summarizes the lesson's stored transcript after the enrolment check.
    this.apiService.post<TranscriptSummaryResponse>('/ai/summarize-transcript', {
      contentId: this.contentId,
      language: this.currentLanguageLabel
    }).subscribe({
      next: (res) => {
        if (res.available) apply(res);
        else unavailable();
        done();
      },
      error: () => {
        unavailable();
        done();
      }
    });
  }

  downloadTranscript(format: 'txt' | 'vtt'): void {
    this.showAiMenu = false;
    let content = '';
    const title = `${(this.videoTitle || 'lecture_transcript').replace(/[^a-zA-Z0-9_-]/g, '_')}_${this.selectedLanguage}`;

    if (format === 'vtt') {
      content = 'WEBVTT\n\n' + this.transcriptLines.map((l, idx) => {
        const start = l.time ?? 0;
        const next = this.transcriptLines.slice(idx + 1).find((n) => n.time !== null);
        const endTime = next?.time ?? start + 10;
        return `${idx + 1}\n00:${this.formatSeconds(start)}.000 --> 00:${this.formatSeconds(endTime)}.000\n${l.text}\n`;
      }).join('\n');
    } else {
      content = `--- ${this.videoTitle || 'Lecture'} Transcript (${this.currentLanguageLabel}) ---\n\n` + 
        this.transcriptLines.map(l => (l.formattedTime ? `[${l.formattedTime}] ` : '') + l.text).join('\n\n');
    }

    const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `${title}.${format}`;
    link.click();
    window.URL.revokeObjectURL(url);
  }

  copyNotes(): void {
    const text = `Study Notes: ${this.extractedNotes.title}\n\nFormulas:\n${this.extractedNotes.formulas.join('\n')}\n\nDefinitions:\n${this.extractedNotes.keyDefinitions.join('\n')}`;
    navigator.clipboard.writeText(text).then(() => {
      this.copied = true;
      setTimeout(() => (this.copied = false), 2500);
      this.cdr.markForCheck();
    });
  }

  private formatSeconds(sec: number): string {
    const m = Math.floor(sec / 60);
    const s = Math.floor(sec % 60);
    return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
  }
}
