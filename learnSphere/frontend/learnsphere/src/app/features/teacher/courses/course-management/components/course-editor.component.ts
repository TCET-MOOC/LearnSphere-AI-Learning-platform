import { Component, EventEmitter, Input, OnChanges, Output, SimpleChanges } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, FormBuilder, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Course, CourseStatus } from '@core/models/course.model';
import { TEACHER_COURSES_COURSE_MANAGEMENT_COURSE_EDITOR_UI } from '@core/content/teacher-courses-course-management-course-editor.ui';

/** W8-14: one entry per line; empty lines dropped. */
function toLines(text: string | null | undefined): string[] {
  return (text ?? '').split(/\r?\n/).map((l) => l.trim()).filter((l) => l.length > 0);
}

/** W8-14 (spec §11.3): at most 10 entries of at most 160 characters. */
function overviewLines(control: AbstractControl): ValidationErrors | null {
  const lines = toLines(control.value);
  if (lines.length > 10) return { tooManyEntries: true };
  if (lines.some((l) => l.length > 160)) return { entryTooLong: true };
  return null;
}

/**
 * CourseEditorComponent is the reactive form for creating/editing a course's
 * core metadata (title, description, department, thumbnail, price, status).
 * Used by CourseManagementComponent for both the "new course" and "edit
 * course" flows.
 */
@Component({
  selector: 'app-course-editor',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  template: `
    <form class="course-form" [formGroup]="form" (ngSubmit)="onSubmit()">
      <label>
        {{ ui.title }}
        <input type="text" formControlName="title" [attr.placeholder]="ui.eGEngineeringMathematics" />
      </label>

      <label class="full">
        {{ ui.description }}
        <textarea formControlName="description" rows="4" [attr.placeholder]="ui.whatWillStudentsLearn"></textarea>
      </label>

      <label>
        {{ ui.department }}
        <input type="text" formControlName="department" [attr.placeholder]="ui.eGMathematics" />
      </label>

      <label>
        {{ ui.thumbnailUrl }}
        <input type="text" formControlName="thumbnail" [attr.placeholder]="ui.https" />
      </label>

      <label>
        {{ ui.price0Free }}
        <input type="number" min="0" formControlName="price" />
      </label>

      <ng-container *ngIf="isEditMode">
        <h3 class="full overview-heading">{{ ui.overviewHeading }}</h3>
        <label class="full">
          {{ ui.subtitle }}
          <input type="text" formControlName="subtitle" maxlength="160" />
        </label>
        <label>
          {{ ui.level }}
          <select formControlName="level">
            <option [ngValue]="null">{{ ui.levelNone }}</option>
            <option value="BEGINNER">{{ ui.levelBeginner }}</option>
            <option value="INTERMEDIATE">{{ ui.levelIntermediate }}</option>
            <option value="ADVANCED">{{ ui.levelAdvanced }}</option>
            <option value="ALL_LEVELS">{{ ui.levelAll }}</option>
          </select>
        </label>
        <label>
          {{ ui.language }}
          <input type="text" formControlName="language" maxlength="35" />
        </label>
        <label class="full">
          {{ ui.learningOutcomes }}
          <textarea formControlName="learningOutcomes" rows="4"></textarea>
        </label>
        <label class="full">
          {{ ui.requirements }}
          <textarea formControlName="requirements" rows="3"></textarea>
        </label>
        <label class="full">
          {{ ui.targetAudience }}
          <textarea formControlName="targetAudience" rows="3"></textarea>
        </label>
        <label class="full">
          {{ ui.previewItem }}
          <select formControlName="previewContentId">
            <option [ngValue]="null">{{ ui.previewNone }}</option>
            <option *ngFor="let v of previewOptions" [ngValue]="v.contentId">{{ v.title }}</option>
          </select>
        </label>
      </ng-container>

      <label *ngIf="isEditMode">
        {{ ui.status }}
        <select formControlName="status">
          <option value="DRAFT">{{ ui.draft }}</option>
          <option value="PENDING">{{ ui.pendingReview }}</option>
          <option value="LIVE">{{ ui.live }}</option>
          <option value="ARCHIVED">{{ ui.archived }}</option>
        </select>
      </label>

      <div class="form-actions full">
        <button type="submit" class="btn btn--primary" [disabled]="form.invalid || saving">
          {{ saving ? 'Saving…' : (isEditMode ? 'Save changes' : 'Create course') }}
        </button>
      </div>
    </form>
  `,
  styles: [`
    .course-form {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 16px;
    }
    /* Phones (360 px audit): one column; fields ran ~100 px past the card. */
    @media (max-width: 599.98px) {
      .course-form { grid-template-columns: minmax(0, 1fr); }
    }
    label {
      display: flex;
      flex-direction: column;
      gap: 6px;
      font-size: 12px;
      font-weight: 600;
      color: var(--text-secondary);
    }
    label.full, .full { grid-column: 1 / -1; }
    .overview-heading { margin: 8px 0 0; font-size: 14px; color: var(--text-primary); }
    input, textarea, select {
      border: 1px solid var(--border-color);
      border-radius: var(--border-radius-md);
      padding: 10px 12px;
      font: 13px 'Inter', sans-serif;
      color: var(--text-primary);
      background: var(--bg-input);
      transition: border-color 0.15s ease, background 0.15s ease;
      resize: vertical;
      box-sizing: border-box;
      width: 100%;
      min-width: 0;
    }
    input:focus, textarea:focus, select:focus {
      outline: none;
      border-color: var(--brand-primary);
      background: var(--bg-surface);
    }
    .form-actions { display: flex; justify-content: flex-end; }
    .btn { border: none; border-radius: var(--border-radius-md); padding: 10px 20px; font: 600 13px 'Inter', sans-serif; cursor: pointer; transition: background-color 0.15s ease, border-color 0.15s ease, color 0.15s ease, box-shadow 0.15s ease, transform 0.15s ease, opacity 0.15s ease; }
    .btn--primary { background: var(--brand-primary); color: var(--palette-white); }
    .btn--primary:hover:not(:disabled) { background: var(--brand-primary-hover); }
    .btn--primary:disabled { opacity: 0.6; cursor: not-allowed; }
  `]
})
export class CourseEditorComponent implements OnChanges {
  /** Template copy (Wave 7 gate): `core/content/teacher-courses-course-management-course-editor.ui.ts`. */
  protected readonly ui = TEACHER_COURSES_COURSE_MANAGEMENT_COURSE_EDITOR_UI;
  @Input() course: Course | null = null;
  @Input() saving = false;
  /** W8-14: the course's own VIDEO items, offered as the free preview (BR-28). */
  @Input() previewOptions: { contentId: number; title: string }[] = [];
  @Output() save = new EventEmitter<Partial<Course> & Record<string, unknown>>();

  form: FormGroup;

  constructor(private fb: FormBuilder) {
    this.form = this.fb.group({
      title: ['', [Validators.required, Validators.maxLength(150)]],
      description: [''],
      department: ['', Validators.required],
      thumbnail: [''],
      price: [0, [Validators.required, Validators.min(0)]],
      status: ['DRAFT'],
      subtitle: ['', Validators.maxLength(160)],
      level: [null],
      language: ['en', [Validators.maxLength(35), Validators.pattern(/^[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*$/)]],
      learningOutcomes: ['', overviewLines],
      requirements: ['', overviewLines],
      targetAudience: ['', overviewLines],
      previewContentId: [null]
    });
  }

  get isEditMode(): boolean {
    return !!this.course?.id;
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['course'] && this.course) {
      this.form.patchValue({
        title: this.course.title,
        description: this.course.description,
        department: this.course.department,
        thumbnail: this.course.thumbnail,
        price: this.course.price,
        status: this.course.status
      });
      const c = this.course as Course & Record<string, unknown>;
      this.form.patchValue({
        subtitle: (c['subtitle'] as string) ?? '',
        level: c['level'] ?? null,
        language: (c['language'] as string) || 'en',
        learningOutcomes: ((c['learningOutcomes'] as string[]) ?? []).join('\n'),
        requirements: ((c['requirements'] as string[]) ?? []).join('\n'),
        targetAudience: ((c['targetAudience'] as string[]) ?? []).join('\n'),
        previewContentId: c['previewContentId'] ?? null
      });
    }
  }

  onSubmit(): void {
    if (this.form.invalid) return;
    const value = this.form.value;
    const payload: Partial<Course> & Record<string, unknown> = {
      title: value.title,
      description: value.description,
      department: value.department,
      thumbnail: value.thumbnail,
      price: value.price
    };
    if (this.isEditMode) {
      payload.status = value.status as CourseStatus;
    }
    if (this.isEditMode) {
      payload['subtitle'] = (value.subtitle ?? '').trim();
      payload['level'] = value.level ?? null;
      payload['language'] = (value.language ?? '').trim() || 'en';
      payload['learningOutcomes'] = toLines(value.learningOutcomes);
      payload['requirements'] = toLines(value.requirements);
      payload['targetAudience'] = toLines(value.targetAudience);
      payload['previewContentId'] = value.previewContentId ?? null;
    }
    this.save.emit(payload);
  }
}
