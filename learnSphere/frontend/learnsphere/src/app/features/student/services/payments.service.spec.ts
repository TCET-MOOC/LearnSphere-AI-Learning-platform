import { isEnrolmentConfirmed } from './payments.service';

/** H-02 (from W8-08): only a confirmed enrolment may be shown as "you are now enrolled". */
describe('isEnrolmentConfirmed', () => {
  it('is true only for the SUCCESS verify response', () => {
    expect(isEnrolmentConfirmed({ status: 'SUCCESS', payment_id: 'pay_1' })).toBe(true);
  });

  it('is false while the enrolment is still pending after a verified payment', () => {
    expect(isEnrolmentConfirmed({ status: 'ENROLLMENT_PENDING', payment_id: 'pay_1' })).toBe(false);
  });

  it('is false for an empty or unexpected response', () => {
    expect(isEnrolmentConfirmed(null)).toBe(false);
    expect(isEnrolmentConfirmed(undefined)).toBe(false);
    expect(isEnrolmentConfirmed({})).toBe(false);
    expect(isEnrolmentConfirmed('SUCCESS')).toBe(false);
  });
});
