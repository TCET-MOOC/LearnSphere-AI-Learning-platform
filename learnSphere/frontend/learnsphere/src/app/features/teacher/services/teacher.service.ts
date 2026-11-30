import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { StudentStanding } from '@core/models/user.model';
import { ApiService } from '@core/services/api.service';
import { Course, Lecture } from '@core/models/course.model';

import type { TrendingCourse } from '@core/models/trending.model';
export type { TrendingCourse } from '@core/models/trending.model';

/**
 * TeacherService handles all API integrations for the teacher workspace.
 * Resolves student standings, warning nudge triggers, and course/lecture
 * authoring (create/update/delete) for the teacher's own courses.
 */
@Injectable({
  providedIn: 'root'
})
export class TeacherService {
  constructor(private apiService: ApiService) {}

  /**
   * Fetches the student standings for a specific course.
   */
  getStudentStandings(courseId: string): Observable<StudentStanding[]> {
    return this.apiService.get<StudentStanding[]>(`/teacher/courses/${courseId}/standings`);
  }

  /**
   * Sends a nudge/warning notification to a specific student about their course progress.
   */
  sendNudge(studentId: number, courseId: string): Observable<{ success: boolean; message: string }> {
    return this.apiService.post<{ success: boolean; message: string }>(`/teacher/courses/${courseId}/nudge/${studentId}`, {});
  }

  // --- Course CRUD ---

  /** All courses owned by the current teacher. */
  getCourses(): Observable<Course[]> {
    return this.apiService.get<Course[]>('/teacher/courses');
  }

  getCourse(id: number): Observable<Course> {
    return this.apiService.get<Course>(`/courses/${id}`);
  }

  createCourse(payload: Partial<Course>): Observable<Course> {
    return this.apiService.post<Course>('/teacher/courses', payload);
  }

  updateCourse(id: number, payload: Partial<Course>): Observable<Course> {
    return this.apiService.put<Course>(`/teacher/courses/${id}`, payload);
  }

  deleteCourse(id: number): Observable<void> {
    return this.apiService.delete<void>(`/teacher/courses/${id}`);
  }

  // --- Module & Content authoring (Sections 3 & 4 of LMS_Entity_Reference.pdf) ---

  createModule(courseId: number, module: { title: string; position?: number }): Observable<any> {
    return this.apiService.post<any>(`/courses/${courseId}/modules`, module);
  }

  updateModule(moduleId: number, module: { title?: string; position?: number }): Observable<any> {
    return this.apiService.put<any>(`/modules/${moduleId}`, module);
  }

  deleteModule(moduleId: number): Observable<void> {
    return this.apiService.delete<void>(`/modules/${moduleId}`);
  }

  addContentToModule(moduleId: number, content: { title: string; contentType: string; filePath: string; durationSeconds?: number }): Observable<any> {
    return this.apiService.post<any>(`/modules/${moduleId}/contents`, content);
  }

  updateContent(contentId: number, content: any): Observable<any> {
    return this.apiService.put<any>(`/contents/${contentId}`, content);
  }

  deleteContent(contentId: number): Observable<void> {
    return this.apiService.delete<void>(`/contents/${contentId}`);
  }


  // --- Lecture CRUD ---

  getLectures(courseId: number): Observable<Lecture[]> {
    return this.apiService.get<Lecture[]>(`/courses/${courseId}/lectures`);
  }

  addLecture(courseId: number, payload: Partial<Lecture>): Observable<Lecture> {
    return this.apiService.post<Lecture>(`/teacher/courses/${courseId}/lectures`, payload);
  }

  updateLecture(lectureId: number, payload: Partial<Lecture>): Observable<Lecture> {
    return this.apiService.put<Lecture>(`/teacher/lectures/${lectureId}`, payload);
  }

  deleteLecture(lectureId: number): Observable<void> {
    return this.apiService.delete<void>(`/teacher/lectures/${lectureId}`);
  }

  /** W8-16: a lesson's stored transcript (course staff may read it; W8-04). */
  getTranscript(contentId: number): Observable<StoredTranscript> {
    return this.apiService.get<StoredTranscript>(`/contents/${contentId}/transcript`);
  }

  /** W8-16: replaces the lesson's transcript (course staff only; 1–100,000 characters). */
  saveTranscript(contentId: number, transcript: string): Observable<StoredTranscript> {
    return this.apiService.put<StoredTranscript>(`/teacher/contents/${contentId}/transcript`, { transcript });
  }

  // --- Trending ---

  /** Top LIVE courses, ranked by enrolments in the last 30 days (W8-06). */
  getTrendingCourses(limit?: number): Observable<TrendingCourse[]> {
    const options = limit ? { params: { limit } } : undefined;
    return this.apiService.get<TrendingCourse[]>('/courses/trending', options);
  }
}

/** `GET /contents/{id}/transcript` and `PUT /teacher/contents/{id}/transcript` (W8-04, W8-16). */
export interface StoredTranscript {
  contentId: number;
  available: boolean;
  transcript: string | null;
  updatedAt: string | null;
}
