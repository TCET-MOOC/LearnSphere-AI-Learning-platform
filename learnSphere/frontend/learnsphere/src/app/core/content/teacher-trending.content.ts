/** Copy for `features/teacher/trending` (W8-06): labels say what the list is ranked by. */
export const TEACHER_TRENDING = {
  subtitle: 'Courses with the most new enrolments in the last 30 days, with their total enrolments.',
  rankedBy: 'New enrolments, last 30 days',
  listSubtitle: 'LIVE courses ranked by new enrolments in the last 30 days',
  listBadge: 'Last 30 days',
  ratingsTitle: 'Course Ratings',
  ratingsSubtitle: 'Average student rating of each trending course',
  ratingLabel: 'Rating',
  noRatings: 'No ratings yet',
  ratingValue: (average: number, count: number): string => `${average} / 5 · ${count} rating${count === 1 ? '' : 's'}`,
  topCourseSub: 'Total enrolments of the #1 course',
} as const;
