import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '@core/auth/auth.service';
import { ErrorHandlerService } from '@core/services/error-handler.service';
import { NotificationService } from '@core/services/notification.service';
import { passwordValidator } from '@core/validators/password.validator';
import { FORGOT_PASSWORD_COPY } from '@core/content/forgot-password.content';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [CommonModule, RouterModule, ReactiveFormsModule],
  templateUrl: './forgot-password.component.html',
  styleUrls: ['./forgot-password.component.scss']
})
export class ForgotPasswordComponent {
  protected readonly copy = FORGOT_PASSWORD_COPY;
  step: 'request' | 'reset' | 'done' = 'request';
  submitting = false;
  errorMessage = '';
  infoMessage = '';

  requestForm: FormGroup;
  resetForm: FormGroup;

  constructor(
    private fb: FormBuilder,
    private router: Router,
    private authService: AuthService,
    private errorHandler: ErrorHandlerService,
    private notificationService: NotificationService
  ) {
    this.requestForm = this.fb.group({
      email: ['', [Validators.required, Validators.email]]
    });
    this.resetForm = this.fb.group({
      token: ['', Validators.required],
      newPassword: ['', [Validators.required, passwordValidator()]]
    });
  }

  get newPasswordControl() {
    return this.resetForm.get('newPassword');
  }

  submitRequest(): void {
    if (this.requestForm.invalid || this.submitting) {
      return;
    }
    this.submitting = true;
    this.errorMessage = '';

    this.authService.forgotPassword(this.requestForm.value).subscribe({
      next: (res: any) => {
        this.submitting = false;
        this.step = 'reset';
        if (res.resetToken) {
          // Demo/test only (H-06): no e-mail delivery exists, so those profiles return the
          // reset token and the screen pre-fills it. Production never returns it.
          this.resetForm.patchValue({ token: res.resetToken });
          this.infoMessage = FORGOT_PASSWORD_COPY.codePrefilled;
        } else {
          this.infoMessage = FORGOT_PASSWORD_COPY.codeGenerated;
        }
      },
      error: (err: HttpErrorResponse) => {
        this.submitting = false;
        this.errorMessage = this.errorHandler.extractMessage(err, FORGOT_PASSWORD_COPY.requestFailed);
      }
    });
  }

  submitReset(): void {
    if (this.resetForm.invalid || this.submitting) {
      return;
    }
    this.submitting = true;
    this.errorMessage = '';

    this.authService.resetPassword(this.resetForm.value).subscribe({
      next: () => {
        this.submitting = false;
        this.step = 'done';
        this.notificationService.success(FORGOT_PASSWORD_COPY.resetDone);
      },
      error: (err: HttpErrorResponse) => {
        this.submitting = false;
        this.errorMessage = this.errorHandler.extractMessage(err, FORGOT_PASSWORD_COPY.resetFailed);
      }
    });
  }

  goToLogin(): void {
    this.router.navigateByUrl('/login');
  }
}
