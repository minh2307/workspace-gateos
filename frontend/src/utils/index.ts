/** Format currency in VND */
export function formatCurrency(amount: number): string {
  return new Intl.NumberFormat('vi-VN', {
    style: 'currency',
    currency: 'VND',
    maximumFractionDigits: 0,
  }).format(amount);
}

/** Format date string */
export function formatDate(dateStr: string): string {
  try {
    return new Intl.DateTimeFormat('vi-VN', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
    }).format(new Date(dateStr));
  } catch {
    return dateStr;
  }
}

/** Format datetime string */
export function formatDateTime(dateStr: string): string {
  try {
    return new Intl.DateTimeFormat('vi-VN', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(dateStr));
  } catch {
    return dateStr;
  }
}

/** Generate a random ID */
export function generateId(): string {
  return `${Date.now()}-${Math.random().toString(36).substring(2, 9)}`;
}

/** Generate a random code */
export function generateCode(prefix: string): string {
  const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789';
  let result = prefix;
  for (let i = 0; i < 8; i++) {
    result += chars.charAt(Math.floor(Math.random() * chars.length));
  }
  return result;
}

/** Validate email format */
export function isValidEmail(email: string): boolean {
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}

/** Validate phone number */
export function isValidPhone(phone: string): boolean {
  return /^(0|\+84)[0-9]{9,10}$/.test(phone.replace(/\s/g, ''));
}

/** Validate password strength */
export function isValidPassword(password: string): boolean {
  return password.length >= 6;
}

/** Truncate text */
export function truncateText(text: string, maxLength: number): string {
  if (text.length <= maxLength) return text;
  return text.substring(0, maxLength) + '...';
}

/** Sanitize HTML to prevent XSS */
export function sanitizeHtml(html: string): string {
  const div = document.createElement('div');
  div.textContent = html;
  return div.innerHTML;
}

/** Get status label in Vietnamese */
export function getStatusLabel(status: string): string {
  const labels: Record<string, string> = {
    ACTIVE: 'Hoạt động',
    MAINTENANCE: 'Bảo trì',
    CLOSED: 'Đã đóng',
    TEMPORARY_STOP: 'Tạm dừng',
    PENDING: 'Chờ xử lý',
    PAID: 'Đã thanh toán',
    CONFIRMED: 'Đã xác nhận',
    CANCELLED: 'Đã hủy',
    REFUNDED: 'Đã hoàn tiền',
    EXPIRED: 'Hết hạn',
    SUCCESS: 'Thành công',
    FAILED: 'Thất bại',
    AVAILABLE: 'Có sẵn',
    RESERVED: 'Đã đặt',
    CHECKED_IN: 'Đã check-in',
    USED: 'Đã sử dụng',
    INACTIVE: 'Không hoạt động',
    OPEN: 'Mở',
    INVESTIGATING: 'Đang xử lý',
    RESOLVED: 'Đã giải quyết',
    QR_GENERATED: 'Đã tạo QR',
    CREATED: 'Đã tạo',
    DRAFT: 'Nháp',
    ISSUED: 'Đã phát hành',
    LOW: 'Thấp',
    MEDIUM: 'Trung bình',
    HIGH: 'Cao',
    CRITICAL: 'Nghiêm trọng',
    ADULT: 'Người lớn',
    CHILD: 'Trẻ em',
    VIP: 'VIP',
    DAILY: 'Vé ngày',
    MONTHLY: 'Vé tháng',
  };
  return labels[status] || status;
}

/** Calculate cart total */
export function calculateCartTotal(items: { subtotal: number }[]): number {
  return items.reduce((sum, item) => sum + item.subtotal, 0);
}

/** Format time remaining (countdown) */
export function formatTimeRemaining(seconds: number): string {
  if (seconds <= 0) return '00:00';
  const mins = Math.floor(seconds / 60);
  const secs = seconds % 60;
  return `${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`;
}

/** Get a device ID for auth (stable per browser) */
export function getDeviceId(): string {
  let deviceId = localStorage.getItem('sp_device_id');
  if (!deviceId) {
    deviceId = `web-${generateId()}`;
    localStorage.setItem('sp_device_id', deviceId);
  }
  return deviceId;
}
