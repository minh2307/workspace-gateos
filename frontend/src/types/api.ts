/* ─── Standardized API Response Types ─── */

export interface ApiResponse<T> {
  status: number;
  message: string;
  data: T;
  timestamp?: string;
  errors?: Record<string, string>;
  success?: boolean;
  errorCode?: string;
  retryable?: boolean;
  provider?: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  first: boolean;
  last: boolean;
  empty: boolean;
}

export interface AppError {
  status?: number;
  code?: string;
  message: string;
  fieldErrors?: Record<string, string>;
  retryable?: boolean;
  provider?: string;
}

export interface ErrorPayload {
  status?: number;
  message?: string;
  errorCode?: string;
  code?: string;
  errors?: Record<string, string>;
  retryable?: boolean;
  provider?: string;
}

/* ─── Auth Types ─── */
export interface LoginRequest {
  username: string;
  password: string;
  deviceId: string;
}

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

export interface RefreshTokenRequest {
  refreshToken: string;
  deviceId: string;
}

export interface RoleDto {
  id: number;
  code: string;
  name: string;
}

export interface UserResponse {
  id: number;
  username: string;
  email: string;
  status: string;
  roles: RoleDto[];
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserResponse;
  role: string[];
}

/* ─── User for UI (derived from TokenResponse) ─── */
export type UserRole = 'CUSTOMER' | 'EMPLOYEE' | 'ADMIN';

export interface User {
  id: number;
  fullName: string;
  email: string;
  phone?: string;
  address?: string;
  membershipTier?: string;
  avatarUrl?: string;
  role: UserRole;
  branchId?: number;
}

/* ─── Park Types ─── */
export interface Park {
  id: number;
  name: string;
  code: string;
  address: string;
  description: string;
  maxCapacity: number;
  openTime: string;
  closeTime: string;
  status: 'ACTIVE' | 'CLOSED' | 'MAINTENANCE';
  imageUrl?: string;
  imageAlt?: string;
  createdAt: string;
  updatedAt: string;
}

/* ─── Zone Types ─── */
export interface Zone {
  id: number;
  name: string;
  code: string;
  description: string;
  maxCapacity: number;
  status: 'ACTIVE' | 'CLOSED';
  parkId?: number;
  parkCode?: string;
  parkName?: string;
  createdAt?: string;
  updatedAt?: string;
}

/* ─── Ride Types ─── */
export interface RideCategory {
  id: number;
  name: string;
  description: string;
  createdAt: string;
}

export interface Ride {
  id: number;
  zone?: Zone;
  zoneId: number;
  zoneCode: string;
  zoneName: string;
  parkId: number;
  parkCode: string;
  parkName: string;
  rideCategory?: RideCategory;
  name: string;
  code: string;
  description: string;
  capacity: number;
  minHeight?: number;
  maxHeight?: number;
  durationSeconds?: number;
  status: 'ACTIVE' | 'MAINTENANCE' | 'CLOSED' | 'TEMPORARY_STOP';
  imageUrl?: string;
  imageAlt?: string;
  createdAt?: string;
  updatedAt?: string;
}

/* ─── Ticket Types ─── */
export type TicketTypeEnum = 'ADULT' | 'CHILD' | 'VIP' | 'DAILY' | 'MONTHLY';

export interface TicketType {
  id: number;
  name: string;
  description: string;
  standardPrice: number;
  minPrice?: number;
  maxPrice?: number;
  totalQuantity: number;
  availableQuantity: number;
  type: TicketTypeEnum;
  status: 'ACTIVE' | 'INACTIVE';
  parkId: number;
  parkCode: string;
  parkName: string;
  createdAt?: string;
}

export type TicketStatus =
  | 'AVAILABLE'
  | 'RESERVED'
  | 'PAID'
  | 'CHECKED_IN'
  | 'USED'
  | 'CANCELLED'
  | 'EXPIRED'
  | 'REFUNDED';

export interface Ticket {
  ticketCode: string;
  ticketType: string;
  status: TicketStatus;
  visitDate: string;
  parkCode: string;
  parkName?: string;
}

/* ─── Cart Types ─── */
export interface CartItem {
  id: number;
  ticketTypeId: number;
  ticketTypeName: string;
  parkName: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}

export interface Cart {
  cartId: number | null;
  items: CartItem[];
  subtotal: number;
  discount: number;
  total: number;
}

/* ─── Order Types ─── */
export type OrderStatus = 'PENDING' | 'PENDING_PAYMENT' | 'CONFIRMED' | 'PAID' | 'CANCELLED' | 'EXPIRED' | 'REFUND_REQUESTED' | 'REFUNDED';

export interface OrderItem {
  type: string;
  quantity: number;
  unitPrice: number;
  totalPrice: number;
}

export interface Order {
  orderCode: string;
  subtotal: number;
  discount: number;
  tax: number;
  total: number;
  status: OrderStatus;
  items: OrderItem[];
  createdAt: string;
}

/* ─── Checkout Types ─── */
export interface CheckoutItem {
  ticketTypeId: number;
  quantity: number;
  date: string;
}

export interface CheckoutRequest {
  fullName: string;
  phone: string;
  email: string;
  paymentMethod: string;
  couponCode?: string;
  items: CheckoutItem[];
}

export interface CheckoutResponse {
  orderId: number;
  orderCode: string;
  payosOrderCode?: number;
  paymentId: number;
  paymentCode: string;
  paymentUrl: string;
  checkoutUrl?: string;
  paymentLinkId?: string;
  qrCode?: string;
  orderStatus?: OrderStatus;
  paymentStatus?: PaymentStatus;
  reservationExpiresAt?: string;
  expiresAt?: string;
  currency?: string;
  description?: string;
  account?: PaymentAccount;
  subtotal: number;
  discount: number;
  total: number;
}

/* ─── Payment Types ─── */
export type PaymentStatus =
  | 'PENDING'
  | 'PROCESSING'
  | 'SUCCESS'
  | 'FAILED'
  | 'EXPIRED'
  | 'CANCELLED'
  | 'MANUAL_REVIEW'
  | 'REFUNDED';

export interface Payment {
  paymentId: number;
  paymentCode: string;
  orderId?: number;
  orderCode: string;
  payosOrderCode?: number;
  method: string;
  amount: number;
  currency: string;
  status: PaymentStatus;
  checkoutUrl?: string;
  paymentLinkId?: string;
  qrCode?: string;
  description?: string;
  account?: PaymentAccount;
  expiresAt?: string;
  paidAt?: string;
}

export interface PaymentAccount {
  bin?: string;
  accountNumber?: string;
  accountName?: string;
}

/* ─── Booking Types ─── */
export type BookingStatus = 'PENDING' | 'PAID' | 'CHECKED_IN' | 'COMPLETED' | 'CANCELLED' | 'EXPIRED';

export interface Booking {
  id: number;
  bookingCode: string;
  totalAmount: number;
  discountAmount: number;
  couponCode?: string;
  expiresAt: string;
  paymentStatus: 'PENDING' | 'PAID' | 'FAILED' | 'REFUNDED';
  status: BookingStatus;
  createdAt: string;
  updatedAt: string;
}

/* ─── Coupon Types ─── */
export interface Promotion {
  id: number;
  name: string;
  description: string;
  startDate: string;
  endDate: string;
  discountType: 'PERCENTAGE' | 'FIXED_AMOUNT';
  value: number;
  status: 'ACTIVE' | 'INACTIVE' | 'EXPIRED';
  createdAt: string;
}

export interface Coupon {
  id: number;
  promotion: Promotion;
  code: string;
  maxUses: number;
  currentUses: number;
  discountAmount: number;
  minOrderValue: number;
  status: 'ACTIVE' | 'EXHAUSTED' | 'EXPIRED' | 'DISABLED';
}

/* ─── Chat Types ─── */
export interface ChatMessage {
  id: string;
  sender: 'USER' | 'ASSISTANT';
  content: string;
  createdAt: string;
  grounded?: boolean;
  fallback?: boolean;
  model?: string;
  provider?: string;
  citations?: Array<string | ChatSource>;
  state?: 'loading' | 'error';
  errorCode?: string;
  retryable?: boolean;
  retryQuestion?: string;
}

export interface ChatSource {
  title: string;
  url?: string;
}

export type ChatMode = 'CUSTOMER' | 'ADMIN' | 'KNOWLEDGE' | 'ANALYTICS' | 'FORECAST';
export interface ChatResponse {
  sessionCode: string | null;
  mode: ChatMode;
  answer: string;
  grounded: boolean;
  fallback: boolean;
  model: string;
  provider?: string;
  citations: string[];
  promptTokens?: number;
  responseTokens?: number;
  createdAt: string;
  dataStatus?: 'AVAILABLE' | 'INSUFFICIENT_DATA' | string;
}
export interface ChatHistoryMessage {
  role: 'USER' | 'ASSISTANT';
  content: string;
  model?: string;
  grounded: boolean;
  fallback: boolean;
  createdAt: string;
}
export interface ChatSession {
  sessionCode: string;
  mode: ChatMode;
  title: string;
  summary?: string;
  createdAt: string;
  updatedAt: string;
  messages: ChatHistoryMessage[];
}

/* ─── Forecast Types ─── */
export type ForecastType = 'VISITOR_DAILY' | 'REVENUE_DAILY' | 'TICKET_DEMAND';

export interface ForecastDataPoint {
  date: string;
  value: number;
  label?: string;
}

export interface ForecastResult {
  forecastCode: string;
  forecastType: ForecastType;
  parkId: number;
  status: 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FALLBACK_COMPLETED' | 'FAILED' | 'INSUFFICIENT_DATA' | 'STALE_ANALYTICS_DATA';
  source?: 'GEMINI' | 'STATISTICAL_FALLBACK';
  modelName?: string;
  forecastFrom: string;
  forecastTo: string;
  predictions: Array<{ date: string; expectedValue: number; lowerBound: number; upperBound: number; confidence: number; peakHours: string[]; riskLevel: string }>;
  summary?: string;
  recommendations: string[];
  errorCode?: string;
  errorMessage?: string;
  requestedAt: string;
  completedAt?: string;
  dataThrough?: string;
  warehouseLagDays?: number;
  historyFrom?: string;
  historyTo?: string;
  qualifyingDayCount?: number;
  forecastMethod?: string;
  explanationProvider?: string;
}

export interface KnowledgeCategory { id:number; code:string; name:string; description?:string; status:'ACTIVE'|'INACTIVE'; updatedAt:string }
export interface KnowledgeArticle { id:number; categoryId:number; categoryName:string; slug:string; title:string; content:string; keywords?:string; audience:'ALL'|'CUSTOMER'|'ADMIN'; status:'ACTIVE'|'INACTIVE'; updatedAt:string }
export interface KnowledgeFaq { id:number; categoryId:number; categoryName:string; question:string; answer:string; keywords?:string; audience:'ALL'|'CUSTOMER'|'ADMIN'; status:'ACTIVE'|'INACTIVE'; sortOrder:number; updatedAt:string }

export interface MaintenanceRecord { maintenanceCode:string; rideCode:string; rideName:string; zoneName:string; parkCode:string; parkName:string; startTime:string; endTime:string; reason:string; status:'SCHEDULED'|'IN_PROGRESS'|'COMPLETED'|'CANCELLED' }
export interface CheckInHistory { ticketCode:string; ticketType:string; parkCode:string; parkName:string; checkInTime:string; scannerId?:string }

/* ─── Incident Types ─── */
export type IncidentSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type IncidentStatus = 'OPEN' | 'INVESTIGATING' | 'RESOLVED' | 'CLOSED';

export interface Incident {
  incidentCode: string;
  zoneCode: string;
  zoneName: string;
  parkCode: string;
  parkName: string;
  description: string;
  severity: IncidentSeverity;
  status: IncidentStatus;
  resolutionDetails?: string;
  createdAt: string;
}

/* ─── Employee Types ─── */
export interface Employee {
  id: number;
  userId: number;
  fullName: string;
  phone: string;
  email: string;
  salary: number;
  hireDate: string;
  status: 'ACTIVE' | 'INACTIVE' | 'RESIGNED';
  createdAt: string;
  updatedAt: string;
}

export interface EmployeeAssignment {
  id: number;
  employeeId: number;
  branchId?: number;
  employeeName: string;
  rideId: number;
  rideName: string;
  shiftDate: string;
  startTime: string;
  endTime: string;
  status: 'SCHEDULED' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED';
}

/* ─── Dashboard Types ─── */
export interface DashboardSummary {
  todayRevenue: number;
  todayVisitors: number;
  pendingBookings: number;
  activeRides: number;
  totalTicketsSold?: number;
  totalIncidents?: number;
  successfulPayments?: number;
}

export interface PeakHourItem {
  hour: number;
  visitorCount: number;
}

export interface RevenueByTypeItem {
  ticketType: string;
  revenue: number;
}

/* ─── Customer Types ─── */
export interface Customer {
  id: number;
  userId: number;
  fullName: string;
  phone: string;
  birthDate?: string;
  gender?: 'MALE' | 'FEMALE' | 'OTHER';
  address?: string;
  status: 'ACTIVE' | 'INACTIVE';
  createdAt: string;
  updatedAt: string;
}

export interface CustomerProfile {
  fullName: string;
  phone?: string;
  birthDate?: string;
  gender?: 'MALE' | 'FEMALE' | 'OTHER';
  address?: string;
}
