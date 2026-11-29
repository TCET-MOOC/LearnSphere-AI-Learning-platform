/** A row of `GET /api/courses/trending` (W8-06): real counts only; `averageRating` is null when unrated. */
export interface TrendingCourse {
  id: number;
  title: string;
  thumbnail: string | null;
  teacherName: string | null;
  teacherId: number | null;
  department: string | null;
  enrolledCount: number;
  recentEnrolments: number;
  recentCompletions: number;
  averageRating: number | null;
  ratingCount: number;
  rank: number;
  rankedBy: 'RECENT_ENROLMENTS_30D';
  windowDays: number;
}
