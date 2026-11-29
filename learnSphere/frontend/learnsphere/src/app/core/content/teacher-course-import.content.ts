/**
 * Copy for the YouTube import in `features/teacher/courses/course-management` (W8-04).
 */
export const TEACHER_COURSE_IMPORT = {
  saved: (imported: number, skipped: number): string =>
    skipped > 0
      ? `Added ${imported} video(s) to the course. ${skipped} already in the course were skipped.`
      : `Added ${imported} video(s) to the course.`,
} as const;
