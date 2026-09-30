import { beforeEach, describe, expect, it, vi } from 'vitest';
import apiClient from '../services/apiClient';
import { authService } from '../services/authService';

vi.mock('../services/apiClient', () => ({
  default: {
    post: vi.fn(),
  },
}));

describe('password reset API contract', () => {
  beforeEach(() => vi.clearAllMocks());

  it('posts the normalized email payload to the OTP request endpoint', async () => {
    vi.mocked(apiClient.post).mockResolvedValue({
      data: { status: 200, success: true, message: 'generic', data: null },
    });

    await authService.requestPasswordResetOtp('person@example.com');

    expect(apiClient.post).toHaveBeenCalledWith('/auth/forgot-password/request', {
      email: 'person@example.com',
    });
  });
});
