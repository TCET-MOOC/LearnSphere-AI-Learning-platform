/**
 * Copy for the lecture player's AI summary and study notes
 * (`features/student/courses/lecture/components/interactive-transcript.component`, W8-02; stored transcript W8-16).
 */
export const TRANSCRIPT_AI = {
  unavailable: 'AI summary is unavailable right now. Try again later.',
  // W8-16: the panel shows only the teacher's stored transcript.
  noTranscript: 'No transcript yet. Your teacher has not added one for this lesson.',
  loading: 'Loading transcript…',
  summaryLanguageTitle: 'Summary language',
  searchPlaceholder: 'Search the transcript…',
} as const;
