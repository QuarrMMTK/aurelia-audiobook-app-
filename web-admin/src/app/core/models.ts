export type UserRole = 'USER' | 'PREMIUM_USER' | 'UPLOADER' | 'MODERATOR' | 'SUPER_ADMIN';
export type UserStatus = 'ACTIVE' | 'SUSPENDED' | 'BANNED';
export type BookStatus = 'DRAFT' | 'PENDING_REVIEW' | 'PUBLISHED' | 'REJECTED' | 'ARCHIVED';
export type ReleaseStatus = 'ONGOING' | 'COMPLETED' | 'HIATUS';

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export interface UserProfile {
  id: string;
  email: string;
  displayName: string;
  role: UserRole;
  status: UserStatus;
  vipActive: boolean;
  vipExpiresAt: string | null;
  suspendedUntil: string | null;
  moderationNote: string | null;
  avatarUrl?: string | null;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  expiresIn: number;
  user: UserProfile;
}

export interface ChapterItem {
  id: string;
  bookId: string;
  chapterNumber: number;
  title: string;
  durationSeconds: number;
  fileSizeBytes: number;
  vipOnly: boolean;
  locked: boolean;
  createdAt: string;
}

export interface BookSeriesSummary {
  id: string;
  title: string;
  description: string | null;
  coverUrl: string | null;
  uploaderId: string;
  bookCount: number;
  publishedBookCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface AudiobookSummary {
  id: string;
  title: string;
  author: string;
  narrator: string | null;
  category: string;
  language: string;
  coverUrl: string | null;
  status: BookStatus;
  releaseStatus: ReleaseStatus;
  vipOnly: boolean;
  uploaderId: string;
  totalDurationSec: number;
  chapterCount: number;
  seriesId: string | null;
  seriesTitle: string | null;
  seriesOrder: number | null;
  reviewNote: string | null;
  publishedAt: string | null;
  updatedAt: string;
}

export interface AudiobookDetail extends AudiobookSummary {
  description: string | null;
  favorited: boolean;
  createdAt: string;
  chapters: ChapterItem[];
}

export interface PresignUploadResponse {
  objectKey: string;
  uploadUrl: string;
  publicUrl: string;
  contentType: string;
  expiresAt: string;
  mode: string;
}

export interface ChapterUploadTicket {
  chapter: ChapterItem;
  upload: PresignUploadResponse;
}

export interface ContentReport {
  id: string;
  bookId: string;
  bookTitle: string;
  chapterId: string | null;
  reporterId: string;
  reporterEmail: string;
  reason: string;
  details: string | null;
  status: 'OPEN' | 'RESOLVED' | 'DISMISSED';
  resolvedById: string | null;
  resolutionNote: string | null;
  createdAt: string;
  resolvedAt: string | null;
}

export interface VipPackage {
  id: string;
  code: string;
  name: string;
  description: string | null;
  durationDays: number;
  priceCents: number;
  currency: string;
  active: boolean;
}

export interface VipGrant {
  id: string;
  userId: string;
  userEmail: string;
  packageId: string | null;
  packageName: string;
  grantedById: string | null;
  startsAt: string;
  endsAt: string;
  amountCents: number;
  currency: string;
  source: string;
  status: string;
  note: string | null;
  createdAt: string;
}

export interface RevenueReport {
  totalRevenueCents: number;
  currency: string;
  totalGrants: number;
  activeGrants: number;
  activeVipUsers: number;
  byPackage: { packageName: string; grantCount: number; revenueCents: number }[];
}

export interface AuditLog {
  id: string;
  actorId: string | null;
  actorEmail: string;
  actorRole: string;
  action: string;
  entityType: string;
  entityId: string | null;
  details: string | null;
  createdAt: string;
}

export interface StorageStatus {
  r2Enabled: boolean;
  bucket: string;
  mode: string;
}
