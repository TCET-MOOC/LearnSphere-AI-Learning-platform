import { ActivateDirective } from '@shared/directives/activate.directive';
import { Component, OnInit, OnDestroy, ChangeDetectorRef, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { Subscription } from 'rxjs';
import { StudentService } from '../../services/student.service';
import { BookmarkService } from '../../services/bookmark.service';
import { Course, Lecture, LectureProgress } from '@core/models/course.model';
import { VideoPlayerComponent, VideoTimeUpdate } from '@shared/components/video-player/video-player.component';
import { LectureGridComponent } from './components/lecture-grid.component';
import { NotesDrawerComponent } from './components/notes-drawer.component';
import { LectureDiscussionComponent } from './components/lecture-discussion.component';
import { InteractiveTranscriptComponent } from './components/interactive-transcript.component';
import { PostVideoQuizComponent } from './components/post-video-quiz.component';
import { CertificateModalComponent, CertificateModalData } from '@shared/components/certificate-modal/certificate-modal.component';
import { CertificateService } from '../../services/certificate.service';
import { AuthService } from '@core/auth/auth.service';
import { AssessmentService } from '../../services/assessment.service';
import { NotificationService } from '@core/services/notification.service';
import { LectureContextService } from '@core/services/lecture-context.service';
import { FormsModule } from '@angular/forms';
import { AssignmentService } from '@core/services/assignment.service';
import { Assignment, AssignmentSubmission } from '@core/models/course.model';
import { 
  LucideAngularModule, 
  BookOpen, 
  FileText, 
  MessageSquare, 
  Bookmark, 
  CheckCircle, 
  Clock, 
  Video, 
  Share2, 
  Layers,
  HelpCircle,
  Award
} from 'lucide-angular';
import { progressPayload, shouldReport } from './watch-progress';
import { COMPLETION_THRESHOLD, CompleteAction, completeAction, lessonPosition, nextLectureId, recordedPercent } from './player-mobile';
import { PLAYER_MOBILE_COPY } from '@core/content/player-mobile.content';
import { STUDENT_COURSES_LECTURE_UI } from '@core/content/student-courses-lecture.ui';

/** Phones get the focus-mode player (approved 360 px redesign); desktop keeps its layout. */
const PHONE_QUERY = '(max-width: 767.98px)';

@Component({
  selector: 'app-student-lecture',
  standalone: true,
  imports: [ActivateDirective, 
    CommonModule, 
    RouterModule, 
    FormsModule,
    LucideAngularModule, 
    VideoPlayerComponent, 
    NotesDrawerComponent, 
    LectureDiscussionComponent,
    InteractiveTranscriptComponent,
    PostVideoQuizComponent,
    CertificateModalComponent
  ],
  templateUrl: './lecture.component.html',
  styleUrls: ['./lecture.component.scss']
})
export class LectureComponent implements OnInit, OnDestroy {
  /** Template copy (Wave 7 gate): `core/content/student-courses-lecture.ui.ts`. */
  protected readonly ui = STUDENT_COURSES_LECTURE_UI;
  @ViewChild(VideoPlayerComponent) videoPlayer?: VideoPlayerComponent;
  @ViewChild(NotesDrawerComponent) notesDrawer?: NotesDrawerComponent;

  /** Getter, not a field: in the combined unit run the content module can initialise after this one. */
  get phoneCopy() {
    return PLAYER_MOBILE_COPY;
  }
  readonly completionThreshold = COMPLETION_THRESHOLD;
  private phoneQuery?: MediaQueryList;
  private readonly onPhoneQueryChange = (e: MediaQueryListEvent) => {
    // "Up next" exists only on phones; widening the window falls back to the desktop default tab.
    if (!e.matches && this.activeBottomTab === 'upnext') {
      this.activeBottomTab = 'discussion';
      this.cdr.markForCheck();
    }
  };

  loading = true;
  courseId: number | null = null;
  course: Course | null = null;
  lectures: Lecture[] = [];

  currentLecture: Lecture | null = null;
  currentProgress: LectureProgress | null = null;
  loadingLecture = false;

  completedIds = new Set<number>();
  private autoCompletedForLecture: number | null = null;
  playbackPosition = 0;
  videoDuration = 0;
  initialSeekTime = 0;
  isBookmarked = false;

  // Anti-cheat cumulative watch tracking
  private cumulativeWatchedSeconds = 0;
  private lastReportedTime = -1;
  /** Whole seconds of honest watch time already sent to the server. */
  private lastReportedWatch = 0;

  // Post-Video Quiz State
  hasLectureQuiz = false;
  showPostQuizModal = false;

  // Certificate Modal State
  showCertModal = false;
  certModalData: CertificateModalData | null = null;
  hasEarnedCertificate = false;

  // Workspace Dynamic Tabs
  activeSidebarTab: 'playlist' | 'transcript' = 'playlist';
  activeBottomTab: 'upnext' | 'discussion' | 'notes' | 'resources' | 'assignments' = 'discussion';
  selectedTranscriptLanguage = 'en';

  // Assignment & Submissions State (Section 4 & 8)
  assignments: Assignment[] = [];
  selectedAssignment: Assignment | null = null;
  mySubmissions = new Map<number, AssignmentSubmission>();
  submissionText = '';
  submissionFileUrl = '';
  submittingAssignment = false;

  private routeSub?: Subscription;
  private querySub?: Subscription;

  onLanguageChange(lang: string): void {
    this.selectedTranscriptLanguage = lang;
  }

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private studentService: StudentService,
    private assignmentService: AssignmentService,
    private bookmarkService: BookmarkService,
    private assessmentService: AssessmentService,
    private certificateService: CertificateService,
    private authService: AuthService,
    private notificationService: NotificationService,
    private lectureContext: LectureContextService,
    private cdr: ChangeDetectorRef
  ) {}


  ngOnInit(): void {
    if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
      this.phoneQuery = window.matchMedia(PHONE_QUERY);
      if (this.phoneQuery.matches) this.activeBottomTab = 'upnext';
      this.phoneQuery.addEventListener?.('change', this.onPhoneQueryChange);
    }

    this.querySub = this.route.queryParams.subscribe(qParams => {
      if (qParams['t']) {
        const t = parseFloat(qParams['t']);
        if (!isNaN(t) && t > 0) {
          this.initialSeekTime = t;
          if (this.videoPlayer) {
            this.videoPlayer.seekTo(t);
          }
        }
      }
    });

    this.routeSub = this.route.paramMap.subscribe(params => {
      const courseIdParam = params.get('courseId');
      const lectureIdParam = params.get('lectureId');
      if (courseIdParam && lectureIdParam) {
        this.loadCourseContext(Number(courseIdParam), Number(lectureIdParam));
      } else if (courseIdParam) {
        this.router.navigate(['/student/courses', courseIdParam, 'player'], { replaceUrl: true });
      } else {
        this.router.navigate(['/student/courses'], { replaceUrl: true });
      }
    });
  }

  ngOnDestroy(): void {
    this.phoneQuery?.removeEventListener?.('change', this.onPhoneQueryChange);
    if (this.routeSub) this.routeSub.unsubscribe();
    if (this.querySub) this.querySub.unsubscribe();
    this.lectureContext.reset();
  }

  private loadCourseContext(courseId: number, lectureId: number): void {
    this.loading = true;
    this.courseId = courseId;
    this.playbackPosition = 0;
    this.videoDuration = 0;
    this.cumulativeWatchedSeconds = 0;
    this.lastReportedTime = -1;
    this.lastReportedWatch = 0;

    this.studentService.getPublicCourse(courseId).subscribe({
      next: (course) => {
        this.course = course;
        this.cdr.markForCheck();
      },
      error: () => {
        this.course = null;
        this.cdr.markForCheck();
      }
    });

    // Load full playlist progress so all completed checkmarks persist on page load/refresh
    this.studentService.getCourseProgress(courseId).subscribe({
      next: (progressList) => {
        this.completedIds.clear();
        progressList.forEach((p) => {
          if (p.completedAt || (p.progressPercent != null && p.progressPercent >= 100)) {
            this.completedIds.add(p.lectureId);
          }
        });
        this.cdr.markForCheck();
      },
      error: () => {}
    });

    // Check if certificate has already been issued for this course
    this.certificateService.getCertificates().subscribe({
      next: (certs) => {
        const match = certs.find(c => c.courseId === courseId);
        if (match) {
          this.hasEarnedCertificate = true;
          this.populateCertData(match);
          this.cdr.markForCheck();
        }
      },
      error: () => {}
    });

    this.studentService.getCourseLectures(courseId).subscribe({
      next: (lectures) => {
        this.lectures = lectures;
        const target = lectures.find(l => l.id === lectureId) || lectures[0] || null;
        this.currentLecture = target;
        this.loading = false;
        this.cdr.markForCheck();

        if (target) {
          this.loadLectureProgress(target.id);
          this.loadLectureBookmarks(target.id);
          this.checkLectureQuiz(target.id);

          // Delegate playback to W2-12 descriptor if canonical content exists
          if (target.contentId) {
            this.studentService.getPlaybackDescriptor(target.contentId).subscribe({
              next: (desc) => {
                if (desc) {
                  const mediaUrl = desc.streamUrl || desc.embedUrl || target.videoUrl;
                  if (mediaUrl) {
                    target.videoUrl = mediaUrl;
                  }
                  this.cdr.markForCheck();
                }
              },
              error: () => {}
            });
          }
        }
        this.loadCourseAssignments(courseId);
      },
      error: () => {
        this.loading = false;
        // If un-enrolled or course not found, return to course details
        this.router.navigate(['/student/courses', courseId]);
        this.cdr.markForCheck();
      }
    });
  }

  loadCourseAssignments(courseId: number): void {
    this.assignmentService.getAssignmentsByCourse(courseId).subscribe({
      next: (list) => {
        this.assignments = list || [];
        if (this.assignments.length > 0 && !this.selectedAssignment) {
          this.selectAssignment(this.assignments[0]);
        }
        this.cdr.markForCheck();
      },
      error: () => { this.assignments = []; }
    });

    this.assignmentService.getMySubmissions().subscribe({
      next: (subs) => {
        this.mySubmissions.clear();
        (subs || []).forEach(s => {
          this.mySubmissions.set(s.assignmentId, s);
        });
        if (this.selectedAssignment) {
          this.selectAssignment(this.selectedAssignment);
        }
        this.cdr.markForCheck();
      },
      error: () => {}
    });
  }

  selectAssignment(assign: Assignment): void {
    this.selectedAssignment = assign;
    const sub = this.mySubmissions.get(assign.assignmentId || 0);
    if (sub) {
      this.submissionText = sub.submissionText || '';
      this.submissionFileUrl = sub.fileUrl || '';
    } else {
      this.submissionText = '';
      this.submissionFileUrl = '';
    }
  }

  submitAssignment(): void {
    if (!this.selectedAssignment || !this.selectedAssignment.assignmentId) return;
    if (!this.submissionText.trim() && !this.submissionFileUrl.trim()) {
      this.notificationService.error('Please provide submission text or a file link.');
      return;
    }
    this.submittingAssignment = true;
    this.assignmentService.submitAssignment(this.selectedAssignment.assignmentId, {
      submissionText: this.submissionText,
      fileUrl: this.submissionFileUrl
    }).subscribe({
      next: (sub) => {
        this.submittingAssignment = false;
        this.mySubmissions.set(sub.assignmentId, sub);
        this.notificationService.success('Assignment submitted successfully!');
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.submittingAssignment = false;
        this.notificationService.error(err?.error?.message || 'Failed to submit assignment.');
        this.cdr.markForCheck();
      }
    });
  }

  private checkLectureQuiz(lectureId: number): void {

    this.assessmentService.getAssessmentsByLecture(lectureId).subscribe({
      next: (tests) => {
        this.hasLectureQuiz = tests && tests.length > 0;
        this.cdr.markForCheck();
      },
      error: () => {
        this.hasLectureQuiz = false;
      }
    });
  }

  onVideoEnded(): void {
    if (this.hasLectureQuiz && this.currentLecture && !this.completedIds.has(this.currentLecture.id)) {
      this.showPostQuizModal = true;
      this.cdr.markForCheck();
    } else if (shouldReport(this.cumulativeWatchedSeconds, this.lastReportedWatch, true)) {
      // Reaching the end is not completion by itself (a seek counts for nothing): report and let the server decide.
      this.reportProgress();
    }
  }

  openQuizModal(): void {
    this.showPostQuizModal = true;
  }

  onQuizPassed(lectureId: number): void {
    this.notificationService.success('Quiz passed! Lecture progress verified.');
    this.markComplete(true);
    this.showPostQuizModal = false;
    this.cdr.markForCheck();
  }

  private loadLectureProgress(lectureId: number): void {
    this.studentService.getWatchProgress(lectureId).subscribe({
      next: (progress: LectureProgress) => {
        this.currentProgress = progress;
        if (progress.completedAt || (progress.progressPercent != null && progress.progressPercent >= 100)) {
          this.completedIds.add(lectureId);
        } else {
          this.completedIds.delete(lectureId);
        }
        this.cdr.markForCheck();
      },
      error: () => {
        this.currentProgress = null;
        this.cdr.markForCheck();
      }
    });
  }

  private loadLectureBookmarks(lectureId: number): void {
    this.bookmarkService.getBookmarksByLecture(lectureId).subscribe({
      next: (bookmarks) => {
        this.isBookmarked = bookmarks && bookmarks.length > 0;
        this.cdr.markForCheck();
      },
      error: () => {
        this.isBookmarked = false;
      }
    });
  }

  onTimeUpdate(update: VideoTimeUpdate): void {
    this.lectureContext.updateContext({
      currentTimestamp: update.currentTime,
      activeCueText: update.activeCueText ?? '',
      courseId: this.courseId,
      contentId: this.currentLecture?.contentId ?? null
    });

    this.playbackPosition = Math.floor(update.currentTime);
    this.videoDuration = Math.floor(update.duration);

    // Cumulative anti-cheat watch increment
    if (this.lastReportedTime >= 0) {
      const delta = update.currentTime - this.lastReportedTime;
      // Normal playback progress delta between 0.1s and 1.5s
      if (delta > 0 && delta <= 1.5) {
        this.cumulativeWatchedSeconds += delta;
      }
    }
    this.lastReportedTime = update.currentTime;

    // BR-25: report honest watch time; completion is decided by the server (>= 90 %).
    if (this.currentLecture && shouldReport(this.cumulativeWatchedSeconds, this.lastReportedWatch, false)) {
      this.reportProgress();
    }
  }

  /** Sends watch time to the server and completes the lecture only when the server says so. */
  private reportProgress(): void {
    const lecture = this.currentLecture;
    if (!lecture) return;
    this.lastReportedWatch = Math.floor(this.cumulativeWatchedSeconds);
    this.studentService.saveProgress(progressPayload(lecture, this.cumulativeWatchedSeconds)).subscribe({
      next: (progress) => {
        if (
          progress?.completedAt &&
          this.currentLecture?.id === lecture.id &&
          !this.completedIds.has(lecture.id) &&
          !this.hasLectureQuiz &&
          this.autoCompletedForLecture !== lecture.id
        ) {
          this.autoCompletedForLecture = lecture.id;
          this.markComplete(false);
        }
      },
      error: () => {
        // Not fatal: the next report carries the full watch time again.
        this.lastReportedWatch = 0;
      }
    });
  }

  onTranscriptSeek(seconds: number): void {
    if (this.videoPlayer) {
      this.videoPlayer.seekTo(seconds);
    }
  }

  onNoteModalOpen(): void {
    if (this.videoPlayer) {
      this.videoPlayer.pause();
    }
  }

  onLectureGridSelect(lectureId: number): void {
    if (this.courseId) {
      this.router.navigate(['/student/courses', this.courseId, 'lectures', lectureId]);
    }
  }

  toggleBookmark(): void {
    if (!this.currentLecture) return;
    const lectureId = this.currentLecture.id;

    if (this.isBookmarked) {
      this.bookmarkService.deleteBookmarkByLecture(lectureId).subscribe({
        next: () => {
          this.isBookmarked = false;
          this.notificationService.success('Bookmark removed');
          this.cdr.markForCheck();
        },
        error: () => {
          this.notificationService.error('Failed to remove bookmark');
        }
      });
    } else {
      this.bookmarkService.createBookmark({
        lectureId: lectureId,
        timestampSeconds: this.playbackPosition,
        label: `Bookmark at ${this.formatTime(this.playbackPosition)}`
      }).subscribe({
        next: () => {
          this.isBookmarked = true;
          this.notificationService.success('Bookmark saved at ' + this.formatTime(this.playbackPosition));
          this.cdr.markForCheck();
        },
        error: () => {
          this.notificationService.error('Failed to save bookmark');
        }
      });
    }
  }

  toggleComplete(): void {
    if (!this.currentLecture) return;
    const lectureId = this.currentLecture.id;

    if (this.completedIds.has(lectureId)) {
      this.studentService.unmarkLectureComplete(lectureId).subscribe({
        next: (progress) => {
          this.completedIds.delete(lectureId);
          this.currentProgress = progress;
          this.notificationService.info('Lecture unmarked as complete');
          this.cdr.markForCheck();
        },
        error: () => {
          this.notificationService.error('Could not update progress');
        }
      });
    } else {
      if (this.hasLectureQuiz) {
        this.openQuizModal();
        return;
      }
      this.markComplete(true);
    }
  }

  markComplete(manual = true): void {
    if (!this.currentLecture) return;
    const lectureId = this.currentLecture.id;
    this.studentService.markLectureComplete(lectureId).subscribe({
      next: (progress) => {
        this.completedIds.add(lectureId);
        this.currentProgress = progress;
        if (manual) {
          this.notificationService.success('Lecture marked as complete');
        }
        this.cdr.markForCheck();
      },
      error: (err) => {
        if (manual) {
          this.notificationService.error(err?.error?.detail || 'Could not update progress');
        }
      }
    });
  }

  // ── Approved 360 px player (focus mode) ──

  /** Recorded progress shown against the 90 % completion mark. */
  get phonePercent(): number {
    const lecture = this.currentLecture;
    if (!lecture) return 0;
    return recordedPercent({
      serverPercent: this.currentProgress?.progressPercent,
      watchedSeconds: this.cumulativeWatchedSeconds,
      durationSeconds: this.videoDuration || lecture.duration || 0,
      completed: this.completedIds.has(lecture.id)
    });
  }

  get phoneLessonLabel(): string {
    if (!this.currentLecture) return '';
    const { index, total } = lessonPosition(this.lectures, this.currentLecture.id);
    return index > 0 ? this.phoneCopy.lessonOf(index, total) : '';
  }

  get nextLessonId(): number | null {
    return this.currentLecture ? nextLectureId(this.lectures, this.currentLecture.id) : null;
  }

  get phoneComplete(): CompleteAction {
    const completed = !!this.currentLecture && this.completedIds.has(this.currentLecture.id);
    return completeAction({ completed, hasQuiz: this.hasLectureQuiz, percent: this.phonePercent });
  }

  get phoneByline(): string {
    return [this.course?.teacherName, this.course?.department].filter(Boolean).join(', ');
  }

  onPhoneComplete(): void {
    const action = this.phoneComplete;
    if (!action.enabled) return;
    if (action.kind === 'quiz') this.openQuizModal();
    else if (action.kind === 'done') this.toggleComplete();
    else this.markComplete(true);
  }

  /** "Add note" opens the Notes tab and its editor at the current timestamp. */
  addPhoneNote(): void {
    this.activeBottomTab = 'notes';
    this.videoPlayer?.pause();
    this.cdr.detectChanges();
    this.notesDrawer?.openNewNote();
  }

  get watchedPercent(): number {
    if (!this.currentLecture) return 0;
    if (this.completedIds.has(this.currentLecture.id)) return 100;
    if (this.videoDuration > 0) {
      return Math.min(99, Math.round((this.playbackPosition / this.videoDuration) * 100));
    }
    return 0;
  }

  get totalCourseDuration(): string {
    const totalSeconds = (this.lectures || []).reduce((acc, l) => acc + (l.duration || 0), 0);
    if (totalSeconds <= 0) {
      return '0m';
    }
    const totalMinutes = Math.max(1, Math.round(totalSeconds / 60));
    const hrs = Math.floor(totalMinutes / 60);
    const mins = totalMinutes % 60;
    return hrs > 0 ? `${hrs}h ${mins}m` : `${mins}m`;
  }

  get courseCompletionPercent(): number {
    if (this.lectures.length === 0) return 0;
    return Math.round((this.completedIds.size / this.lectures.length) * 100);
  }

  openCertificateModal(): void {
    if (!this.courseId) return;
    if (this.hasEarnedCertificate && this.certModalData) {
      this.showCertModal = true;
      this.cdr.markForCheck();
      return;
    }

    this.certificateService.issueCertificate(this.courseId, 'STANDARD').subscribe({
      next: (cert) => {
        this.hasEarnedCertificate = true;
        this.populateCertData(cert);
        this.showCertModal = true;
        this.notificationService.success('🏆 Certificate of Achievement unlocked & verified!');
        this.cdr.markForCheck();
      },
      error: (err) => {
        const msg = err?.error?.message || 'Could not generate certificate. Please ensure all lectures are completed.';
        this.notificationService.error(msg);
      }
    });
  }

  private populateCertData(cert: any): void {
    const user = this.authService.currentUser;
    this.certModalData = {
      id: cert.id,
      courseId: this.courseId || cert.courseId,
      courseName: this.course?.title || cert.courseTitle || 'Masterclass',
      date: cert.issuedAt ? new Date(cert.issuedAt).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }) : new Date().toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }),
      teacher: cert.instructorName ? `Prof. ${cert.instructorName}` : (this.course?.teacherName ? `Prof. ${this.course.teacherName}` : 'Faculty Board'),
      certId: cert.verificationCode || `LS-2026-${cert.id || 'CERT'}`,
      studentName: cert.studentName || user?.fullName || 'Student',
      collegeName: user?.collegeName || 'Thakur College of Engineering & Technology',
      type: (cert.type as any) || 'STANDARD'
    };
  }

  formatTime(seconds: number | undefined | null): string {
    if (!seconds || seconds <= 0) return '00:00';
    const hrs = Math.floor(seconds / 3600);
    const mins = Math.floor((seconds % 3600) / 60);
    const secs = Math.floor(seconds % 60);

    if (hrs > 0) {
      return `${hrs}:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`;
    }
    return `${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`;
  }
}
