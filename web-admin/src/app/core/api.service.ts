import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  ApiResponse,
  AudiobookDetail,
  AudiobookSummary,
  AuditLog,
  BookSeriesSummary,
  ChapterUploadTicket,
  ContentReport,
  PageResponse,
  PresignUploadResponse,
  ReleaseStatus,
  RevenueReport,
  StorageStatus,
  UserProfile,
  UserRole,
  UserStatus,
  VipGrant,
  VipPackage
} from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl;

  // Storage
  getStorageStatus(): Promise<ApiResponse<StorageStatus>> {
    return firstValueFrom(this.http.get<ApiResponse<StorageStatus>>(`${this.base}/storage/status`));
  }

  presignUpload(payload: {
    bookId: string;
    kind: 'CHAPTER_AUDIO' | 'BOOK_COVER';
    filename: string;
    contentType: string;
  }): Promise<ApiResponse<PresignUploadResponse>> {
    return firstValueFrom(
      this.http.post<ApiResponse<PresignUploadResponse>>(`${this.base}/storage/presign-upload`, payload)
    );
  }

  async uploadFileToPresignedUrl(uploadUrl: string, file: File, contentType: string): Promise<void> {
    const response = await fetch(uploadUrl, {
      method: 'PUT',
      headers: { 'Content-Type': contentType },
      body: file
    });
    if (!response.ok) {
      throw new Error(`Upload failed with HTTP ${response.status}`);
    }
  }

  uploadBookCover(bookId: string, file: File): Promise<ApiResponse<AudiobookDetail>> {
    const formData = new FormData();
    formData.append('file', file);
    return firstValueFrom(
      this.http.post<ApiResponse<AudiobookDetail>>(`${this.base}/storage/books/${bookId}/cover`, formData)
    );
  }

  // Studio
  listStudioSeries(): Promise<ApiResponse<BookSeriesSummary[]>> {
    return firstValueFrom(this.http.get<ApiResponse<BookSeriesSummary[]>>(`${this.base}/studio/series`));
  }

  createSeries(payload: { title: string; description?: string; coverUrl?: string }): Promise<ApiResponse<BookSeriesSummary>> {
    return firstValueFrom(this.http.post<ApiResponse<BookSeriesSummary>>(`${this.base}/studio/series`, payload));
  }

  deleteSeries(seriesId: string): Promise<ApiResponse<void>> {
    return firstValueFrom(this.http.delete<ApiResponse<void>>(`${this.base}/studio/series/${seriesId}`));
  }

  listStudioBooks(): Promise<ApiResponse<AudiobookSummary[]>> {
    return firstValueFrom(this.http.get<ApiResponse<AudiobookSummary[]>>(`${this.base}/studio/books`));
  }

  getBookDetail(bookId: string): Promise<ApiResponse<AudiobookDetail>> {
    return firstValueFrom(this.http.get<ApiResponse<AudiobookDetail>>(`${this.base}/books/${bookId}`));
  }

  createBook(payload: {
    title: string;
    author: string;
    narrator?: string;
    description?: string;
    category: string;
    language?: string;
    vipOnly: boolean;
    releaseStatus?: ReleaseStatus;
    coverUrl?: string;
    seriesId?: string;
    seriesOrder?: number;
  }): Promise<ApiResponse<AudiobookDetail>> {
    return firstValueFrom(
      this.http.post<ApiResponse<AudiobookDetail>>(`${this.base}/studio/books`, payload)
    );
  }

  updateReleaseStatus(bookId: string, releaseStatus: ReleaseStatus): Promise<ApiResponse<AudiobookDetail>> {
    return firstValueFrom(
      this.http.patch<ApiResponse<AudiobookDetail>>(`${this.base}/studio/books/${bookId}/release-status`, {
        releaseStatus
      })
    );
  }

  bulkAddChapters(
    bookId: string,
    chapters: {
      chapterNumber: number;
      title: string;
      filename: string;
      contentType: string;
      durationSeconds: number;
      fileSizeBytes: number;
      vipOnly: boolean;
    }[]
  ): Promise<ApiResponse<ChapterUploadTicket[]>> {
    return firstValueFrom(
      this.http.post<ApiResponse<ChapterUploadTicket[]>>(`${this.base}/studio/books/${bookId}/chapters/bulk`, {
        chapters
      })
    );
  }

  deleteChapter(bookId: string, chapterId: string): Promise<ApiResponse<void>> {
    return firstValueFrom(
      this.http.delete<ApiResponse<void>>(`${this.base}/studio/books/${bookId}/chapters/${chapterId}`)
    );
  }

  submitBookForReview(bookId: string): Promise<ApiResponse<AudiobookDetail>> {
    return firstValueFrom(
      this.http.post<ApiResponse<AudiobookDetail>>(`${this.base}/studio/books/${bookId}/submit`, {})
    );
  }

  // Moderation
  getReviewQueue(): Promise<ApiResponse<AudiobookSummary[]>> {
    return firstValueFrom(this.http.get<ApiResponse<AudiobookSummary[]>>(`${this.base}/moderation/queue`));
  }

  approveBook(bookId: string, note: string): Promise<ApiResponse<AudiobookSummary>> {
    return firstValueFrom(
      this.http.post<ApiResponse<AudiobookSummary>>(`${this.base}/moderation/books/${bookId}/approve`, { note })
    );
  }

  rejectBook(bookId: string, reason: string): Promise<ApiResponse<AudiobookSummary>> {
    return firstValueFrom(
      this.http.post<ApiResponse<AudiobookSummary>>(`${this.base}/moderation/books/${bookId}/reject`, { reason })
    );
  }

  listReports(status?: string): Promise<ApiResponse<ContentReport[]>> {
    const params = status ? new HttpParams().set('status', status) : undefined;
    return firstValueFrom(
      this.http.get<ApiResponse<ContentReport[]>>(`${this.base}/moderation/reports`, { params })
    );
  }

  resolveReport(
    reportId: string,
    status: 'RESOLVED' | 'DISMISSED',
    resolutionNote: string
  ): Promise<ApiResponse<ContentReport>> {
    return firstValueFrom(
      this.http.post<ApiResponse<ContentReport>>(`${this.base}/moderation/reports/${reportId}/resolve`, {
        status,
        resolutionNote
      })
    );
  }

  // Users
  listUsers(filter?: { role?: UserRole; status?: UserStatus; q?: string }): Promise<ApiResponse<PageResponse<UserProfile>>> {
    let params = new HttpParams().set('size', '50');
    if (filter?.role) params = params.set('role', filter.role);
    if (filter?.status) params = params.set('status', filter.status);
    if (filter?.q) params = params.set('q', filter.q);
    return firstValueFrom(this.http.get<ApiResponse<PageResponse<UserProfile>>>(`${this.base}/users`, { params }));
  }

  suspendUser(userId: string, reason: string, durationHours: number): Promise<ApiResponse<UserProfile>> {
    return firstValueFrom(
      this.http.post<ApiResponse<UserProfile>>(`${this.base}/users/${userId}/suspend`, { reason, durationHours })
    );
  }

  banUser(userId: string, reason: string): Promise<ApiResponse<UserProfile>> {
    return firstValueFrom(
      this.http.post<ApiResponse<UserProfile>>(`${this.base}/users/${userId}/ban`, { reason })
    );
  }

  releaseUser(userId: string, reason: string): Promise<ApiResponse<UserProfile>> {
    return firstValueFrom(
      this.http.post<ApiResponse<UserProfile>>(`${this.base}/users/${userId}/release`, { reason })
    );
  }

  createModerator(payload: { email: string; password: string; displayName: string }): Promise<ApiResponse<UserProfile>> {
    return firstValueFrom(this.http.post<ApiResponse<UserProfile>>(`${this.base}/users/moderators`, payload));
  }

  updateUserRole(userId: string, role: UserRole): Promise<ApiResponse<UserProfile>> {
    return firstValueFrom(this.http.patch<ApiResponse<UserProfile>>(`${this.base}/users/${userId}/role`, { role }));
  }

  // Subscriptions & Owner
  listPackages(): Promise<ApiResponse<VipPackage[]>> {
    return firstValueFrom(this.http.get<ApiResponse<VipPackage[]>>(`${this.base}/subscriptions/packages`));
  }

  listGrants(): Promise<ApiResponse<VipGrant[]>> {
    return firstValueFrom(this.http.get<ApiResponse<VipGrant[]>>(`${this.base}/subscriptions/grants`));
  }

  grantVip(payload: {
    userId: string;
    packageId?: string;
    durationDays?: number;
    amountCents?: number;
    note?: string;
  }): Promise<ApiResponse<VipGrant>> {
    return firstValueFrom(this.http.post<ApiResponse<VipGrant>>(`${this.base}/subscriptions/grants`, payload));
  }

  revokeGrant(grantId: string): Promise<ApiResponse<VipGrant>> {
    return firstValueFrom(
      this.http.post<ApiResponse<VipGrant>>(`${this.base}/subscriptions/grants/${grantId}/revoke`, {})
    );
  }

  getRevenueReport(): Promise<ApiResponse<RevenueReport>> {
    return firstValueFrom(this.http.get<ApiResponse<RevenueReport>>(`${this.base}/subscriptions/reports/revenue`));
  }

  getAuditLogs(page = 0, size = 30, action?: string): Promise<ApiResponse<PageResponse<AuditLog>>> {
    let params = new HttpParams().set('page', String(page)).set('size', String(size));
    if (action) params = params.set('action', action);
    return firstValueFrom(this.http.get<ApiResponse<PageResponse<AuditLog>>>(`${this.base}/audit/logs`, { params }));
  }
}
