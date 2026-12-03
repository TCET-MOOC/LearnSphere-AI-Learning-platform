import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { ForgotPasswordComponent } from './forgot-password.component';
import { AuthService } from '@core/auth/auth.service';
import { NotificationService } from '@core/services/notification.service';

/**
 * H-06: outside demo/test the backend no longer returns the reset token (it let anyone reset any
 * account). With no e-mail delivery yet, the screen must not tell the user to "enter the code below"
 * as if it had been sent; it points them to their administrator instead.
 */
describe('ForgotPasswordComponent request outcome (H-06)', () => {
  function submit(response: Record<string, unknown>) {
    TestBed.configureTestingModule({
      imports: [ForgotPasswordComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { forgotPassword: () => of(response) } },
        { provide: NotificationService, useValue: { success: vi.fn(), info: vi.fn(), error: vi.fn() } },
      ],
    });
    const fixture = TestBed.createComponent(ForgotPasswordComponent);
    fixture.detectChanges();
    fixture.componentInstance.requestForm.setValue({ email: 'student@college.test' });
    fixture.componentInstance.submitRequest();
    fixture.detectChanges();
    return fixture;
  }

  it('without a returned token, says no code was sent and who can help', () => {
    const fixture = submit({ message: 'If an account exists for that email, a reset link has been sent.' });
    const status = (fixture.nativeElement as HTMLElement).querySelector('[role="status"]')?.textContent ?? '';
    expect(status).toMatch(/administrator/i);
    expect(status).not.toMatch(/enter it below/i);
    expect(fixture.componentInstance.resetForm.value.token).toBe('');
  });

  it('with a returned token (demo/test), pre-fills it', () => {
    const fixture = submit({ message: 'ok', resetToken: 'tok-123' });
    expect(fixture.componentInstance.resetForm.value.token).toBe('tok-123');
  });
});
