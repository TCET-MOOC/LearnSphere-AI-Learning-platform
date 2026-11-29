import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { CourseFeedback } from '@core/models/course.model';
import { CourseOutline, InstructorProfile, PreviewDescriptor, PublicCourse } from '@core/models/public-course.model';

/** W8-14/W8-15: public reads for the course page and instructor profile (no session needed). */
@Injectable({ providedIn: 'root' })
export class PublicCourseService {
  constructor(private api: ApiService) {}

  getCourse(courseId: number): Observable<PublicCourse> {
    return this.api.get<PublicCourse>(`/courses/${courseId}`);
  }

  getOutline(courseId: number): Observable<CourseOutline> {
    return this.api.get<CourseOutline>(`/courses/${courseId}/outline`);
  }

  getInstructor(teacherId: number): Observable<InstructorProfile> {
    return this.api.get<InstructorProfile>(`/instructors/${teacherId}`);
  }

  getReviews(courseId: number): Observable<CourseFeedback[]> {
    return this.api.get<CourseFeedback[]>(`/courses/${courseId}/feedback`);
  }

  /** Only the course's preview item answers without enrolment (W8-13). */
  getPlayback(contentId: number): Observable<PreviewDescriptor> {
    return this.api.get<PreviewDescriptor>(`/contents/${contentId}/playback`);
  }
}
