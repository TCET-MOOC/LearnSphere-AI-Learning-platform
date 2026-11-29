import { Course } from './course.model';

/** W8-10: server-computed course stats (never client-supplied, AC-27). */
export interface CourseStats {
  enrolledCount: number;
  totalVideoSeconds: number;
  itemCount: number;
  ratingAverage: number | null;
  ratingCount: number;
}

/** W8-10: public instructor summary on a course (no e-mail). */
export interface CourseInstructor {
  id: number;
  name: string;
  avatarUrl: string | null;
  headline: string | null;
}

export type CourseLevel = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED' | 'ALL_LEVELS';

/** `GET /api/courses/{id}` for a LIVE course (W8-10). */
export interface PublicCourse extends Course {
  subtitle: string | null;
  level: CourseLevel | null;
  language: string;
  learningOutcomes: string[];
  requirements: string[];
  targetAudience: string[];
  previewContentId: number | null;
  updatedAt: string | null;
  stats: CourseStats;
  instructor: CourseInstructor | null;
}

/** `GET /api/courses/{id}/outline` (W8-11): titles, types and lengths only. */
export interface OutlineItem {
  contentId: number;
  title: string;
  type: string;
  durationSeconds: number;
  position: number;
  isPreview: boolean;
}

export interface OutlineModule {
  moduleId: number;
  title: string;
  position: number;
  items: OutlineItem[];
}

export interface CourseOutline {
  courseId: number;
  modules: OutlineModule[];
}

/** `GET /api/instructors/{id}` (W8-12). */
export interface InstructorProfile {
  id: number;
  name: string;
  avatarUrl: string | null;
  headline: string | null;
  bio: string | null;
  department: string | null;
  college: string | null;
  stats: { liveCourses: number; studentsTaught: number; ratingAverage: number | null; ratingCount: number };
  courses: { id: number; title: string; subtitle: string | null; thumbnail: string | null; level: CourseLevel | null; price: number | null; department: string | null }[];
}

/** `GET /api/contents/{id}/playback` (W2-12; W8-13 preview). */
export interface PreviewDescriptor {
  contentId: number;
  sourceType: 'YOUTUBE' | 'UPLOAD' | 'EXTERNAL' | string;
  embedUrl?: string | null;
  streamUrl?: string | null;
  mimeType?: string | null;
}
