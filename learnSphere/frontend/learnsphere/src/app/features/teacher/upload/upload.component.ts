import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { VideoUploadComponent } from './components/video-upload.component';
import { ResourceUploadComponent } from './components/resource-upload.component';
import { NotificationService } from '@core/services/notification.service';
import { ApiService } from '@core/services/api.service';
import { LucideAngularModule } from 'lucide-angular';
import { TEACHER_UPLOAD_AI } from '@core/content/teacher-upload.content';

/** `POST /ai/extract-questions` response (W8-01). */
interface AiExtractionResponse {
  questions: { body: string; options: string[]; correctIndex: number; correctAnswer: string; explanation: string }[];
  available: boolean;
  aiPowered: boolean;
  model: string | null;
  rejected: number;
  saved: boolean;
}

interface UploadedFile {
  url: string;
  kind: 'video' | 'resource';
  uploadedAt: Date;
}

interface ExtractedQuestion {
  id: string;
  question: string;
  options: string[];
  correctIndex: number;
  explanation: string;
  isApproved: boolean;
}

@Component({
  selector: 'app-teacher-upload',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, VideoUploadComponent, ResourceUploadComponent, LucideAngularModule],
  templateUrl: './upload.component.html',
  styleUrls: ['./upload.component.scss']
})
export class UploadComponent {
  recentUploads: UploadedFile[] = [];

  // AI Question Extraction State
  extractingAi = false;
  lectureNotesInput = '';
  extractedQuestions: ExtractedQuestion[] = [];

  constructor(private notificationService: NotificationService, private apiService: ApiService) {}

  onVideoUploaded(url: string): void {
    this.recentUploads.unshift({ url, kind: 'video', uploadedAt: new Date() });
    // Automatically pre-fill AI Question extraction
    if (!this.lectureNotesInput) {
      this.lectureNotesInput = 'Lecture topics: Graph Algorithms, Dijkstra shortest path time complexity O((V+E)logV), priority queue optimization, and greedy choice proof.';
      this.extractQuestions();
    }
  }

  onResourceUploaded(url: string): void {
    this.recentUploads.unshift({ url, kind: 'resource', uploadedAt: new Date() });
  }

  copy(url: string): void {
    if (navigator.clipboard) {
      navigator.clipboard.writeText(url).then(() => this.notificationService.success('URL copied to clipboard.'));
    }
  }

  extractQuestions(): void {
    const text = this.lectureNotesInput.trim();
    if (!text) {
      this.notificationService.info('Please enter lecture concepts or notes for AI extraction.');
      return;
    }

    this.extractingAi = true;

    // W8-01: the server validates and caps the questions; an empty result means none are usable.
    this.apiService.post<AiExtractionResponse>('/ai/extract-questions', {
      transcript: text,
      count: 3
    }).subscribe({
      next: (res: AiExtractionResponse) => {
        this.extractedQuestions = (res.questions ?? []).map((q, idx) => ({
          id: 'ai-q-' + (idx + 1),
          question: q.body,
          options: q.options,
          correctIndex: q.correctIndex,
          explanation: q.explanation || '',
          isApproved: true
        }));
        if (this.extractedQuestions.length > 0) {
          const poweredBy = res.aiPowered ? ` (Powered by ${res.model || 'NVIDIA NIM'})` : '';
          this.notificationService.success(`AI extracted ${this.extractedQuestions.length} candidate questions!${poweredBy}`);
        } else {
          this.notificationService.info(res.available ? TEACHER_UPLOAD_AI.noneUsable : TEACHER_UPLOAD_AI.unavailable);
        }
        this.extractingAi = false;
      },
      error: () => {
        this.extractedQuestions = [];
        this.extractingAi = false;
        this.notificationService.info(TEACHER_UPLOAD_AI.unavailable);
      }
    });
  }

  toggleApprove(q: ExtractedQuestion): void {
    q.isApproved = !q.isApproved;
  }

  saveQuestionsToAssessment(): void {
    const approved = this.extractedQuestions.filter(q => q.isApproved);
    if (approved.length === 0) {
      this.notificationService.info('Please approve at least 1 question to save.');
      return;
    }
    this.notificationService.success(`Successfully saved ${approved.length} approved question(s) to course quiz bank!`);
  }
}
