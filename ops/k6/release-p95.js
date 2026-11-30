// W8-09 release readiness, H-03 performance — p95 check of the NFR-02 hot paths on demo seed data
// (PLAN §4 NFR-02, §10.1).
//
// Budgets: catalogue, course detail, resume/player, media descriptor, in-player quiz, dashboard and
// the live playback descriptor (our API only; the video provider is excluded) p95 < 1 s. Each path is tagged `name:<path>` and has its own threshold, so one slow path
// fails the run (k6 exits non-zero).
//
// Run against a demo-profile stack (never production — it signs in as the seeded student):
//   docker run --rm -i --network host -e BASE_URL=http://localhost:8080 \
//     -e STUDENT_EMAIL=student@learnsphere.com -e STUDENT_PASSWORD="$SEED_PASSWORD" \
//     grafana/k6:0.54.0 run - < ops/k6/release-p95.js
// The live descriptor needs a LIVE session: setup() signs in as the demo teacher (TEACHER_EMAIL,
// TEACHER_PASSWORD, default = STUDENT_PASSWORD) and creates, sources and starts one on the
// student's first course. It writes data, so run it on a disposable demo stack only.
// Optional: VUS (default 10), DURATION (default 60s).
import http from 'k6/http';
import { check, fail } from 'k6';

const BASE = (__ENV.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
const BUDGET_MS = 1000;
const PATHS = ['catalogue', 'course_detail', 'course_outline', 'trending', 'dashboard_courses', 'dashboard_certificates',
  'dashboard_live', 'resume', 'player_lectures', 'media_descriptor', 'player_quiz', 'live_descriptor'];

export const options = {
  scenarios: {
    hot_paths: { executor: 'constant-vus', vus: Number(__ENV.VUS || 10), duration: __ENV.DURATION || '60s' },
  },
  thresholds: Object.assign(
    { http_req_failed: ['rate<0.01'], checks: ['rate>0.99'] },
    ...PATHS.map((p) => ({ [`http_req_duration{name:${p}}`]: [`p(95)<${BUDGET_MS}`] })),
  ),
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'max'],
};

function getJson(url, params) {
  const res = http.get(url, params);
  if (res.status !== 200) fail(`setup: GET ${url} → ${res.status}`);
  return res.json();
}

export function setup() {
  const email = __ENV.STUDENT_EMAIL || 'student@learnsphere.com';
  const password = __ENV.STUDENT_PASSWORD;
  if (!password) fail('STUDENT_PASSWORD is required (the demo SEED_PASSWORD).');
  const login = http.post(`${BASE}/api/auth/login`, JSON.stringify({ email, password }),
    { headers: { 'Content-Type': 'application/json' } });
  if (login.status !== 200) fail(`setup: login → ${login.status}`);
  const token = login.json('token');
  const auth = { headers: { Authorization: `Bearer ${token}` } };

  const enrolled = getJson(`${BASE}/api/student/courses`, auth);
  if (!Array.isArray(enrolled) || enrolled.length === 0) fail('setup: the demo student has no enrolled course');
  const courseId = enrolled[0].id;
  const lectures = getJson(`${BASE}/api/courses/${courseId}/lectures`, auth);
  if (!Array.isArray(lectures) || lectures.length === 0) fail(`setup: course ${courseId} has no lectures`);
  // The media descriptor needs a CourseContent id. A seed without course_content cannot measure it;
  // say so instead of passing silently (its threshold then has no samples).
  const withContent = lectures.find((l) => l.contentId);
  if (!withContent) console.warn(`NOT MEASURED media_descriptor: course ${courseId} has no lecture with a contentId`);

  const catalogue = getJson(`${BASE}/api/courses?page=0&size=12`);
  const items = Array.isArray(catalogue) ? catalogue : catalogue.content || [];
  const live = items.find((c) => c.status === 'LIVE') || items[0];
  if (!live) fail('setup: the public catalogue is empty');

  // H-03: a LIVE session with a YouTube source on the student's course, so the live descriptor is measured.
  const teacherLogin = http.post(`${BASE}/api/auth/login`, JSON.stringify({
    email: __ENV.TEACHER_EMAIL || 'teacher@learnsphere.com', password: __ENV.TEACHER_PASSWORD || password }),
  { headers: { 'Content-Type': 'application/json' } });
  let liveSessionId = null;
  if (teacherLogin.status === 200) {
    const tAuth = { headers: { Authorization: `Bearer ${teacherLogin.json('token')}`, 'Content-Type': 'application/json' } };
    const created = http.post(`${BASE}/api/teacher/live-sessions`, JSON.stringify({ courseId, title: 'k6 live descriptor',
      scheduledAt: new Date(Date.now() + 60000).toISOString().slice(0, 19) }), tAuth);
    const id = created.status === 200 ? created.json('id') : null;
    const sourced = id && http.put(`${BASE}/api/teacher/live-sessions/${id}/source`,
      JSON.stringify({ sourceType: 'YOUTUBE_LIVE', providerVideoId: 'dQw4w9WgXcQ' }), tAuth);
    const started = sourced && sourced.status === 200 && http.put(`${BASE}/api/teacher/live-sessions/${id}/start`, null, tAuth);
    if (started && started.status === 200) liveSessionId = id;
  }
  if (!liveSessionId) console.warn('NOT MEASURED live_descriptor: could not create and start a live session as the teacher');

  return { token, courseId, lectureId: (withContent || lectures[0]).id, contentId: withContent ? withContent.contentId : null,
    publicCourseId: live.id, liveSessionId };
}

export default function (data) {
  const auth = (name) => ({ headers: { Authorization: `Bearer ${data.token}` }, tags: { name } });
  const anon = (name) => ({ tags: { name } });
  const reqs = [
    ['catalogue', `${BASE}/api/courses?page=0&size=12`, anon('catalogue')],
    ['course_detail', `${BASE}/api/courses/${data.publicCourseId}`, anon('course_detail')],
    ['course_outline', `${BASE}/api/courses/${data.publicCourseId}/outline`, anon('course_outline')],
    ['trending', `${BASE}/api/courses/trending?limit=6`, anon('trending')],
    ['dashboard_courses', `${BASE}/api/student/courses`, auth('dashboard_courses')],
    ['dashboard_certificates', `${BASE}/api/certificates`, auth('dashboard_certificates')],
    ['dashboard_live', `${BASE}/api/student/live-sessions`, auth('dashboard_live')],
    ['resume', `${BASE}/api/student/courses/${data.courseId}/resume`, auth('resume')],
    ['player_lectures', `${BASE}/api/courses/${data.courseId}/lectures`, auth('player_lectures')],
    ...(data.contentId ? [['media_descriptor', `${BASE}/api/contents/${data.contentId}/playback`, auth('media_descriptor')]] : []),
    ['player_quiz', `${BASE}/api/assessments/lecture/${data.lectureId}`, auth('player_quiz')],
    ...(data.liveSessionId ? [['live_descriptor', `${BASE}/api/student/live-sessions/${data.liveSessionId}`, auth('live_descriptor')]] : []),
  ];
  const responses = http.batch(reqs.map(([, url, params]) => ['GET', url, null, params]));
  responses.forEach((res, i) => check(res, { [`${reqs[i][0]} 200`]: (r) => r.status === 200 }));
}
