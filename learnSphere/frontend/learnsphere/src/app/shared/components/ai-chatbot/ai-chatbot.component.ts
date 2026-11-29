import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService } from '@core/services/api.service';
import { LectureContextService } from '@core/services/lecture-context.service';
import { LucideAngularModule } from 'lucide-angular';
import { A11yCopy } from '@core/content/a11y.content';
import { AI_CHATBOT } from '@core/content/ai-chatbot.content';

interface ChatMessage {
  id: string;
  sender: 'user' | 'bot';
  text: string;
  time: string;
}

@Component({
  selector: 'app-ai-chatbot',
  standalone: true,
  imports: [CommonModule, FormsModule, LucideAngularModule],
  templateUrl: './ai-chatbot.component.html',
  styleUrls: ['./ai-chatbot.component.scss']
})
export class AiChatbotComponent implements OnInit {
  protected readonly a11y = A11yCopy.text;
  isOpen = false;
  inputMessage = '';
  loading = false;

  messages: ChatMessage[] = [
    {
      id: '1',
      sender: 'bot',
      text: AI_CHATBOT.greeting,
      time: 'Just now'
    }
  ];

  suggestions: string[] = [...AI_CHATBOT.suggestions];

  constructor(
    private apiService: ApiService,
    private lectureContext: LectureContextService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {}

  toggleChat(): void {
    this.isOpen = !this.isOpen;
  }

  closeChat(): void {
    this.isOpen = false;
  }

  sendMessage(textToSend?: string): void {
    const text = (textToSend || this.inputMessage).trim();
    if (!text || this.loading) return;

    this.messages.push({
      id: Date.now().toString(),
      sender: 'user',
      text,
      time: 'Just now'
    });

    this.inputMessage = '';
    this.loading = true;
    this.cdr.markForCheck();

    const ctx = this.lectureContext.snapshot;
    const payload: Record<string, unknown> = { message: text };
    // W8-03: ground the answer on the course and lesson being watched (the server checks enrolment).
    if (ctx.courseId) {
      payload['courseId'] = ctx.courseId;
      if (ctx.contentId) payload['contentId'] = ctx.contentId;
    }
    if (ctx.currentTimestamp > 0 || !!ctx.activeCueText) {
      payload['currentTimestamp'] = ctx.currentTimestamp;
      payload['activeCueText'] = ctx.activeCueText;
    }

    this.apiService.post<{ reply: string; suggestions?: string[] }>('/chatbot/ask', payload).subscribe({
      next: (res) => {
        this.messages.push({
          id: (Date.now() + 1).toString(),
          sender: 'bot',
          text: res.reply,
          time: 'Just now'
        });
        if (res.suggestions && res.suggestions.length > 0) {
          this.suggestions = res.suggestions;
        }
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.messages.push({
          id: (Date.now() + 1).toString(),
          sender: 'bot',
          text: AI_CHATBOT.unavailable,
          time: 'Just now'
        });
        this.loading = false;
        this.cdr.markForCheck();
      }
    });
  }

  useSuggestion(suggestion: string): void {
    this.sendMessage(suggestion);
  }
}
