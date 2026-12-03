import { Routes } from '@angular/router';
import { LandingComponent } from './features/landing/landing.component';
import { authGuard } from './core/auth/auth.guard';
import { UserRole } from './core/models/user.model';
import { PageTitleCopy } from '@core/content/page-titles.content';

const T = PageTitleCopy.text;

/**
 * W7-02: only the landing page is in the initial bundle. Public screens load on demand;
 * the student, teacher and admin areas are lazy route groups (`features/<role>/<role>.routes.ts`)
 * that keep their guards per screen. `data.preloadFor` lets RolePreloadingStrategy fetch the
 * signed-in user's own area after login, and never another role's.
 */
export const routes: Routes = [
  { path: '', title: T.landing, component: LandingComponent, pathMatch: 'full' },
  { path: 'login', title: T.login, loadComponent: () => import('./features/auth/login/login.component').then((m) => m.LoginComponent) },
  { path: 'register', title: T.register, loadComponent: () => import('./features/auth/register/register.component').then((m) => m.RegisterComponent) },
  { path: 'forgot-password', title: T.forgotPassword, loadComponent: () => import('./features/auth/forgot-password/forgot-password.component').then((m) => m.ForgotPasswordComponent) },
  { path: 'verify-college', title: T.verifyCollege, loadComponent: () => import('./features/auth/verify-college/verify-college.component').then((m) => m.VerifyCollegeComponent), canActivate: [authGuard] },
  { path: 'verify-certificate', title: T.verifyCertificate, loadComponent: () => import('./features/public/verify-certificate/verify-certificate.component').then((m) => m.VerifyCertificateComponent) },
  { path: 'verify-certificate/:code', title: T.verifyCertificate, loadComponent: () => import('./features/public/verify-certificate/verify-certificate.component').then((m) => m.VerifyCertificateComponent) },
  // Older alias of the certificate link; one canonical screen route (W7-06).
  // H-03: function form, so the prerender/dev SSR engine substitutes the parameter (a string target is sent literally).
  { path: 'verify/certificate/:code', redirectTo: ({ params }) => `/verify-certificate/${params['code']}` },
  { path: 'payment/checkout/:courseId', title: T.checkout, loadComponent: () => import('./features/payment/checkout.component').then((m) => m.CheckoutComponent), canActivate: [authGuard] },
  { path: 'payment/success', title: T.paymentSuccess, loadComponent: () => import('./features/payment/payment-success.component').then((m) => m.PaymentSuccessComponent), canActivate: [authGuard] },
  // W8-14 (spec §11.1; A-29): public course page for signed-out visitors (SCR-12 public state).
  { path: 'courses/:id', title: T.publicCourse, loadComponent: () => import('./features/public/course/public-course.component').then((m) => m.PublicCourseComponent) },
  // W8-15 (spec §11.2; A-29): public instructor profile (SCR-62), linked from the course page's instructor card.
  { path: 'instructors/:id', title: T.instructor, loadComponent: () => import('./features/public/instructor-profile/instructor-profile.component').then((m) => m.InstructorProfileComponent) },
  {
    path: 'student',
    loadChildren: () => import('./features/student/student.routes').then((m) => m.STUDENT_ROUTES),
    data: { preloadFor: UserRole.STUDENT },
  },
  {
    path: 'teacher',
    loadChildren: () => import('./features/teacher/teacher.routes').then((m) => m.TEACHER_ROUTES),
    data: { preloadFor: UserRole.TEACHER },
  },
  {
    path: 'admin',
    loadChildren: () => import('./features/admin/admin.routes').then((m) => m.ADMIN_ROUTES),
    data: { preloadFor: UserRole.ADMIN },
  },

  { path: '**', title: T.notFound, loadComponent: () => import('./features/not-found/not-found.component').then((m) => m.NotFoundComponent) },
];
