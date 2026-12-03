/**
 * Page titles per route (H-04; WCAG 2.4.2 Page Titled). `PageTitleStrategy` shows them as
 * "<screen> — LearnSphere AI"; the landing page keeps the full product title. Names follow the
 * screen contracts in `spec §4` (`e2e/visual/screen-contracts.ts`).
 *
 * Read through a class static, as `a11y.content.ts` explains (shared by several lazy chunks).
 */
const COPY = {
  product: 'LearnSphere AI',
  landing: 'LearnSphere AI — Online Learning Platform',

  login: 'Sign in',
  register: 'Create account',
  forgotPassword: 'Reset password',
  verifyCollege: 'College verification',
  verifyCertificate: 'Verify a certificate',
  checkout: 'Checkout',
  paymentSuccess: 'Payment successful',
  publicCourse: 'Course overview',
  instructor: 'Instructor profile',
  notFound: 'Page not found',

  studentDashboard: 'Student dashboard',
  studentCourses: 'My courses',
  studentExplore: 'Explore courses',
  studentCourseDetail: 'Course details',
  studentPlayer: 'Opening course',
  studentLecture: 'Lecture player',
  studentNotes: 'Notes',
  studentBookmarks: 'Bookmarks',
  studentMessages: 'Messages',
  studentLeaderboard: 'Leaderboard',
  studentDiscussion: 'Discussion',
  studentCertificates: 'Certificates',
  studentPurchases: 'Purchases',
  studentLive: 'Live sessions',
  studentLiveRoom: 'Live session room',
  studentAssessments: 'Assessments',
  studentQuiz: 'Quiz attempt',
  studentSettings: 'Settings',
  studentAnnouncements: 'Announcements',
  studentNotifications: 'Notifications',
  studentProfile: 'Profile',

  teacherDashboard: 'Teacher dashboard',
  teacherCourses: 'My courses (teacher)',
  teacherStudents: 'Students & standings',
  teacherNewCourse: 'New course',
  teacherCourseEditor: 'Course editor',
  teacherUpload: 'Upload content',
  teacherAssessments: 'Assessments (teacher)',
  teacherDiscussion: 'Discussion (teacher)',
  teacherMessages: 'Messages (teacher)',
  teacherLive: 'Live sessions (teacher)',
  teacherTrending: 'Trending courses',
  teacherRoyalties: 'Royalties',
  teacherSettings: 'Settings (teacher)',
  teacherAnnouncements: 'Announcements (teacher)',
  teacherNotifications: 'Notifications (teacher)',
  teacherProfile: 'Profile (teacher)',

  adminDashboard: 'Admin dashboard',
  adminUsers: 'User governance',
  adminMessages: 'Messages (admin)',
  adminPayouts: 'Payouts',
  adminFlagged: 'Moderation',
  adminSentiment: 'Sentiment',
  adminSettings: 'Settings (admin)',
  adminAnnouncements: 'Announcements (admin)',
  adminNotifications: 'Notifications (admin)',
  adminProfile: 'Profile (admin)',
  adminColleges: 'Colleges & affiliations',
  adminReports: 'Reports',
  adminRevenue: 'Revenue',
  adminCourses: 'Course approvals',
} as const;

export class PageTitleCopy {
  static readonly text = COPY;
}
