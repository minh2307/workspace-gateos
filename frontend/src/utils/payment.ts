import type { PaymentStatus } from '../types';

export const TERMINAL_PAYMENT_STATUSES: ReadonlySet<PaymentStatus> = new Set([
  'SUCCESS', 'FAILED', 'EXPIRED', 'CANCELLED', 'REFUNDED', 'MANUAL_REVIEW',
]);

export function shouldPollPayment(status: PaymentStatus, startedAt: number, now: number, maxMs = 300_000): boolean {
  return !TERMINAL_PAYMENT_STATUSES.has(status) && now - startedAt < maxMs;
}
