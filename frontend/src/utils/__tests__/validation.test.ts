import {
  validateEmail,
  validateNewPassword,
  validateOtp,
  validatePasswordMatch,
  validateRequired,
} from '../validation';

describe('Validation Utilities', () => {
  describe('validateRequired', () => {
    it('returns error when value is empty or spaces', () => {
      expect(validateRequired('', 'Name')).toBe('Name is required');
      expect(validateRequired('   ', 'Name')).toBe('Name is required');
    });

    it('returns undefined when value is provided', () => {
      expect(validateRequired('Alice', 'Name')).toBeUndefined();
    });
  });

  describe('validateEmail', () => {
    it('returns error when email is empty', () => {
      expect(validateEmail('')).toBe('Email is required');
    });

    it('returns error for invalid email formats', () => {
      expect(validateEmail('invalid-email')).toBe('Enter a valid email address');
      expect(validateEmail('test@')).toBe('Enter a valid email address');
      expect(validateEmail('@domain.com')).toBe('Enter a valid email address');
    });

    it('returns undefined for valid emails', () => {
      expect(validateEmail('user@example.com')).toBeUndefined();
      expect(validateEmail('name.surname@company.ca')).toBeUndefined();
    });
  });

  describe('validateNewPassword', () => {
    it('returns error when password is empty', () => {
      expect(validateNewPassword('')).toBe('Password is required');
    });

    it('returns error when password is less than 8 characters', () => {
      expect(validateNewPassword('1234567')).toBe(
        'Password must be at least 8 characters',
      );
    });

    it('returns undefined when password is 8 characters or more', () => {
      expect(validateNewPassword('12345678')).toBeUndefined();
      expect(validateNewPassword('SecurePass123!')).toBeUndefined();
    });
  });

  describe('validatePasswordMatch', () => {
    it('returns error when confirm password is empty', () => {
      expect(validatePasswordMatch('password', '')).toBe(
        'Please confirm your password',
      );
    });

    it('returns error when passwords do not match', () => {
      expect(validatePasswordMatch('password123', 'different')).toBe(
        'Passwords do not match',
      );
    });

    it('returns undefined when passwords match', () => {
      expect(validatePasswordMatch('password123', 'password123')).toBeUndefined();
    });
  });

  describe('validateOtp', () => {
    it('returns error when code is empty', () => {
      expect(validateOtp('')).toBe('Reset code is required');
      expect(validateOtp('   ')).toBe('Reset code is required');
    });

    it('returns error when code is not exactly 6 digits', () => {
      expect(validateOtp('12345')).toBe('Reset code must be 6 digits');
      expect(validateOtp('1234567')).toBe('Reset code must be 6 digits');
      expect(validateOtp('12a456')).toBe('Reset code must be 6 digits');
    });

    it('returns undefined for a 6-digit code, including leading zeros', () => {
      expect(validateOtp('012345')).toBeUndefined();
    });
  });
});
