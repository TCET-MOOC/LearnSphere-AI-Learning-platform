/** Copy for the public instructor profile (SCR-62, W8-15; spec §11.2). Labels for server figures only (AC-27). */
export const INSTRUCTOR_PROFILE = {
  loading: 'Loading instructor…',
  notFound: 'This instructor profile is not available.',
  backHome: 'Back to LearnSphere',
  eyebrow: 'Instructor',
  stats: {
    liveCourses: 'Live courses',
    students: 'Students taught',
    rating: (n: number) => `Average rating · ${n} ${n === 1 ? 'review' : 'reviews'}`,
  },
  coursesTitle: 'Courses',
  free: 'Free',
  levels: {
    BEGINNER: 'Beginner',
    INTERMEDIATE: 'Intermediate',
    ADVANCED: 'Advanced',
    ALL_LEVELS: 'All levels',
  },
} as const;
