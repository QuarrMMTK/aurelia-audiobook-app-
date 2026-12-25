import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { AudiobookDetail, AudiobookSummary, BookSeriesSummary, ReleaseStatus, StorageStatus } from '../../core/models';

interface QueuedChapter {
  chapterNumber: number;
  title: string;
  file: File;
  durationSeconds: number;
  vipOnly: boolean;
}

@Component({
  selector: 'app-studio',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="page-header">
      <div>
        <h1 class="page-title">Uploader Studio</h1>
        <p class="page-subtitle">Create audiobooks, upload chapters in bulk to Cloudflare R2, and submit for moderation.</p>
      </div>
      @if (storageStatus()) {
        <span class="badge" [class.badge-published]="storageStatus()!.r2Enabled" [class.badge-pending]="!storageStatus()!.r2Enabled">
          Storage: {{ storageStatus()!.mode }} ({{ storageStatus()!.bucket }})
        </span>
      }
    </div>

    @if (error()) {
      <div class="alert alert-error">{{ error() }}</div>
    }
    @if (message()) {
      <div class="alert alert-success">{{ message() }}</div>
    }

    <div class="studio-grid">
      <!-- Create New Book -->
      <section class="card">
        <h2 class="section-title">New Audiobook Draft</h2>
        <form (ngSubmit)="createBook()" class="stack">
          <div class="form-grid">
            <div class="field">
              <label>Title</label>
              <input class="input" name="title" [(ngModel)]="form.title" required placeholder="e.g. Echoes of the Valley" />
            </div>
            <div class="field">
              <label>Author</label>
              <input class="input" name="author" [(ngModel)]="form.author" required placeholder="Author name" />
            </div>
            <div class="field">
              <label>Narrator</label>
              <input class="input" name="narrator" [(ngModel)]="form.narrator" placeholder="Narrator name" />
            </div>
            <div class="field">
              <label>Category</label>
              <input class="input" name="category" [(ngModel)]="form.category" required placeholder="Mystery, Fiction, Tech..." />
            </div>
            <div class="field">
              <label>Release Status</label>
              <select class="select" name="releaseStatus" [(ngModel)]="form.releaseStatus">
                <option value="ONGOING">Releasing (Ongoing)</option>
                <option value="COMPLETED">Finished (Completed)</option>
                <option value="HIATUS">On Hiatus</option>
              </select>
            </div>
            <div class="field">
              <label>Series (optional)</label>
              <select class="select" name="seriesId" [(ngModel)]="form.seriesId">
                <option value="">Standalone audiobook</option>
                @for (s of seriesList(); track s.id) {
                  <option [value]="s.id">{{ s.title }}</option>
                }
              </select>
            </div>
            @if (form.seriesId) {
              <div class="field">
                <label>Book # in Series</label>
                <input class="input" type="number" min="1" name="seriesOrder" [(ngModel)]="form.seriesOrder" placeholder="1" />
              </div>
            }
          </div>

          <div class="field">
            <label>Description</label>
            <textarea class="textarea" name="description" rows="2" [(ngModel)]="form.description" placeholder="Short summary shown in mobile app"></textarea>
          </div>

          <div class="actions-row">
            <label class="checkbox-label">
              <input type="checkbox" name="vipOnly" [(ngModel)]="form.vipOnly" />
              VIP-only audiobook
            </label>
            <button type="submit" class="btn btn-primary" [disabled]="creating()">
              {{ creating() ? 'Creating...' : 'Create Draft' }}
            </button>
          </div>
        </form>
      </section>

      <!-- Series Management -->
      <section class="card">
        <h2 class="section-title">Series ({{ seriesList().length }})</h2>
        <form (ngSubmit)="createSeries()" class="form-grid" style="margin-bottom: 1rem;">
          <div class="field">
            <label>New Series Title</label>
            <input class="input" name="seriesTitle" [(ngModel)]="seriesForm.title" required placeholder="e.g. Coastal Noir Collection" />
          </div>
          <div class="field">
            <label>Description</label>
            <input class="input" name="seriesDesc" [(ngModel)]="seriesForm.description" placeholder="Short series overview" />
          </div>
          <div class="field" style="justify-content: flex-end;">
            <button type="submit" class="btn btn-secondary">Create Series</button>
          </div>
        </form>
        <div class="table-wrap">
          <table>
            <thead>
              <tr><th>Series</th><th>Books</th><th>Published</th><th>Action</th></tr>
            </thead>
            <tbody>
              @for (s of seriesList(); track s.id) {
                <tr>
                  <td>
                    <div class="book-title">{{ s.title }}</div>
                    @if (s.description) {
                      <div class="muted-sm">{{ s.description }}</div>
                    }
                  </td>
                  <td>{{ s.bookCount }}</td>
                  <td>{{ s.publishedBookCount }}</td>
                  <td>
                    <button type="button" class="btn btn-danger btn-sm" (click)="removeSeries(s)">Delete</button>
                  </td>
                </tr>
              } @empty {
                <tr><td colspan="4" class="muted-sm">No series yet. Create one above to group related audiobooks.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>

      <!-- My Books List -->
      <section class="card">
        <div class="card-header-row">
          <h2 class="section-title">My Audiobooks ({{ books().length }})</h2>
          <button type="button" class="btn btn-secondary btn-sm" (click)="loadBooks()">Refresh</button>
        </div>

        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Title</th>
                <th>Status</th>
                <th>Release</th>
                <th>Episodes</th>
                <th>Access</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              @for (book of books(); track book.id) {
                <tr [class.selected-row]="selectedBook()?.id === book.id">
                  <td>
                    <div class="book-cell">
                      @if (book.coverUrl) {
                        <img [src]="book.coverUrl" [alt]="book.title" class="cover-thumb" />
                      } @else {
                        <div class="cover-thumb cover-placeholder">♪</div>
                      }
                      <div>
                        <div class="book-title">{{ book.title }}</div>
                        <div class="muted-sm">{{ book.author }} · {{ book.category }}</div>
                        @if (book.seriesTitle) {
                          <div class="series-tag">Series: {{ book.seriesTitle }}{{ book.seriesOrder ? ' · #' + book.seriesOrder : '' }}</div>
                        }
                        @if (book.reviewNote) {
                          <div class="review-note">Note: {{ book.reviewNote }}</div>
                        }
                      </div>
                    </div>
                  </td>
                  <td><span class="badge" [class]="statusBadge(book.status)">{{ book.status }}</span></td>
                  <td>
                    <select
                      class="select"
                      style="width: 132px; padding: 0.3rem 0.45rem; font-size: 0.78rem;"
                      [ngModel]="book.releaseStatus"
                      (ngModelChange)="changeReleaseStatus(book, $event)"
                      [attr.aria-label]="'Release status for ' + book.title"
                    >
                      <option value="ONGOING">Releasing</option>
                      <option value="COMPLETED">Finished</option>
                      <option value="HIATUS">Hiatus</option>
                    </select>
                  </td>
                  <td>{{ book.chapterCount }} Episode{{ book.chapterCount === 1 ? '' : 's' }}</td>
                  <td>
                    <span class="badge" [class.badge-vip]="book.vipOnly" [class.badge-draft]="!book.vipOnly">
                      {{ book.vipOnly ? 'VIP' : 'FREE' }}
                    </span>
                  </td>
                  <td>
                    <div class="actions-row">
                      <button type="button" class="btn btn-secondary btn-sm" (click)="selectBook(book.id)">
                        Manage
                      </button>
                      @if (book.status === 'DRAFT' || book.status === 'REJECTED') {
                        <button type="button" class="btn btn-success btn-sm" (click)="submitForReview(book.id)">
                          Submit
                        </button>
                      }
                    </div>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="6" class="muted-sm">No audiobooks yet. Create your first draft above.</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>

      <!-- Bulk Chapter Uploader -->
      @if (selectedBook(); as book) {
        <section class="card">
          <div class="card-header-row">
            <div>
              <h2 class="section-title">Manage — {{ book.title }}</h2>
              <p class="muted-sm">Upload a local book cover (stored on this server) and manage audio chapters.</p>
            </div>
            <button type="button" class="btn btn-secondary btn-sm" (click)="selectedBook.set(null)">Close</button>
          </div>

          <div class="cover-bar">
            @if (book.coverUrl) {
              <img [src]="book.coverUrl" [alt]="book.title" class="cover-preview" />
            } @else {
              <div class="cover-preview cover-placeholder">No Cover</div>
            }
            <div class="cover-controls">
              <div class="book-title">Book Cover Image (Local Machine Storage)</div>
              <div class="muted-sm">Accepted: JPEG, PNG, or WebP up to 5 MB. Stored on disk under <code>COVERS_DIR</code>.</div>
              <div class="actions-row" style="margin-top: 0.5rem;">
                <input type="file" accept="image/jpeg,image/png,image/webp" [disabled]="uploadingCover()" (change)="onCoverSelected($event, book.id)" />
                @if (uploadingCover()) {
                  <span class="muted-sm">Saving cover...</span>
                }
              </div>
              @if (book.coverUrl) {
                <div class="muted-sm" style="margin-top: 0.35rem; word-break: break-all;">URL: {{ book.coverUrl }}</div>
              }
            </div>
          </div>

          <div class="upload-bar">
            <input type="file" multiple accept="audio/*" (change)="onFilesSelected($event)" />
            <button type="button" class="btn btn-primary" [disabled]="uploading() || queuedChapters().length === 0" (click)="uploadQueuedChapters()">
              {{ uploading() ? 'Uploading...' : 'Upload ' + queuedChapters().length + ' Chapter(s)' }}
            </button>
          </div>

          @if (queuedChapters().length > 0) {
            <div class="table-wrap" style="margin-bottom: 1rem;">
              <table>
                <thead>
                  <tr>
                    <th>#</th>
                    <th>Chapter Title</th>
                    <th>File</th>
                    <th>Duration (s)</th>
                    <th>VIP</th>
                  </tr>
                </thead>
                <tbody>
                  @for (q of queuedChapters(); track $index) {
                    <tr>
                      <td><input class="input" style="width:72px" type="number" min="1" [(ngModel)]="q.chapterNumber" /></td>
                      <td><input class="input" [(ngModel)]="q.title" /></td>
                      <td class="muted-sm">{{ q.file.name }}</td>
                      <td><input class="input" style="width:96px" type="number" min="0" [(ngModel)]="q.durationSeconds" /></td>
                      <td><input type="checkbox" [(ngModel)]="q.vipOnly" /></td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }

          <div class="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>#</th>
                  <th>Title</th>
                  <th>Duration</th>
                  <th>Tier</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                @for (ch of book.chapters; track ch.id) {
                  <tr>
                    <td>{{ ch.chapterNumber }}</td>
                    <td>{{ ch.title }}</td>
                    <td>{{ formatDuration(ch.durationSeconds) }}</td>
                    <td>
                      <span class="badge" [class.badge-vip]="ch.vipOnly" [class.badge-draft]="!ch.vipOnly">
                        {{ ch.vipOnly ? 'VIP' : 'FREE' }}
                      </span>
                    </td>
                    <td>
                      <button type="button" class="btn btn-danger btn-sm" (click)="removeChapter(book.id, ch.id)">
                        Delete
                      </button>
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="5" class="muted-sm">No chapters uploaded yet.</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </section>
      }
    </div>
  `,
  styles: [`
    .studio-grid { display: flex; flex-direction: column; gap: 1.25rem; }
    .stack { display: flex; flex-direction: column; gap: 0.9rem; }
    .section-title { margin: 0 0 0.75rem; font-size: 1.05rem; }
    .card-header-row { display: flex; justify-content: space-between; align-items: center; gap: 1rem; margin-bottom: 0.75rem; flex-wrap: wrap; }
    .checkbox-label { display: inline-flex; align-items: center; gap: 0.45rem; font-size: 0.875rem; color: var(--text-muted); }
    .book-title { font-weight: 600; }
    .muted-sm { color: var(--text-muted); font-size: 0.8rem; }
    .series-tag { font-size: 0.76rem; color: var(--primary); font-weight: 600; margin-top: 0.15rem; }
    .review-note { font-size: 0.78rem; color: #b45309; margin-top: 0.2rem; }
    .selected-row { background: #eff6ff; }
    .book-cell { display: flex; align-items: center; gap: 0.7rem; }
    .cover-thumb {
      width: 38px;
      height: 54px;
      border-radius: 6px;
      object-fit: cover;
      flex-shrink: 0;
      border: 1px solid var(--border);
    }
    .cover-preview {
      width: 84px;
      height: 120px;
      border-radius: 10px;
      object-fit: cover;
      flex-shrink: 0;
      border: 1px solid var(--border);
    }
    .cover-placeholder {
      display: grid;
      place-items: center;
      background: var(--surface-muted);
      color: var(--text-muted);
      font-size: 0.72rem;
      font-weight: 600;
      text-align: center;
    }
    .cover-bar {
      display: flex;
      align-items: center;
      gap: 1rem;
      padding: 0.85rem;
      border: 1px solid var(--border);
      border-radius: 10px;
      margin-bottom: 1rem;
      background: var(--bg);
      flex-wrap: wrap;
    }
    .cover-controls { flex: 1 1 240px; min-width: 0; }
    .upload-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1rem;
      padding: 0.85rem;
      border: 1px dashed var(--border);
      border-radius: 10px;
      margin-bottom: 1rem;
      background: var(--bg);
      flex-wrap: wrap;
    }
  `]
})
export class StudioComponent implements OnInit {
  private readonly api = inject(ApiService);

  readonly books = signal<AudiobookSummary[]>([]);
  readonly seriesList = signal<BookSeriesSummary[]>([]);
  readonly selectedBook = signal<AudiobookDetail | null>(null);
  readonly storageStatus = signal<StorageStatus | null>(null);
  readonly queuedChapters = signal<QueuedChapter[]>([]);
  readonly creating = signal(false);
  readonly uploading = signal(false);
  readonly uploadingCover = signal(false);
  readonly error = signal<string | null>(null);
  readonly message = signal<string | null>(null);

  form: {
    title: string;
    author: string;
    narrator: string;
    description: string;
    category: string;
    vipOnly: boolean;
    releaseStatus: ReleaseStatus;
    seriesId: string;
    seriesOrder: number | null;
  } = {
    title: '',
    author: '',
    narrator: '',
    description: '',
    category: 'Fiction',
    vipOnly: false,
    releaseStatus: 'ONGOING',
    seriesId: '',
    seriesOrder: null
  };

  seriesForm = {
    title: '',
    description: ''
  };

  async ngOnInit(): Promise<void> {
    await Promise.all([this.loadBooks(), this.loadSeries(), this.loadStorageStatus()]);
  }

  async loadSeries(): Promise<void> {
    try {
      const res = await this.api.listStudioSeries();
      this.seriesList.set(res.data);
    } catch (err) {
      this.setErr(err);
    }
  }

  async createSeries(): Promise<void> {
    if (!this.seriesForm.title.trim()) return;
    this.clearAlerts();
    try {
      const res = await this.api.createSeries({
        title: this.seriesForm.title.trim(),
        description: this.seriesForm.description.trim() || undefined
      });
      this.seriesForm = { title: '', description: '' };
      this.message.set(`Created series "${res.data.title}".`);
      await this.loadSeries();
    } catch (err) {
      this.setErr(err);
    }
  }

  async removeSeries(series: BookSeriesSummary): Promise<void> {
    this.clearAlerts();
    try {
      await this.api.deleteSeries(series.id);
      this.message.set(`Deleted series "${series.title}" (linked books kept as standalone).`);
      await Promise.all([this.loadSeries(), this.loadBooks()]);
    } catch (err) {
      this.setErr(err);
    }
  }

  async loadStorageStatus(): Promise<void> {
    try {
      const res = await this.api.getStorageStatus();
      this.storageStatus.set(res.data);
    } catch {
      // Ignore optional status badge error
    }
  }

  async loadBooks(): Promise<void> {
    this.error.set(null);
    try {
      const res = await this.api.listStudioBooks();
      this.books.set(res.data);
    } catch (err) {
      this.setErr(err);
    }
  }

  async createBook(): Promise<void> {
    this.creating.set(true);
    this.clearAlerts();
    try {
      const res = await this.api.createBook({
        title: this.form.title.trim(),
        author: this.form.author.trim(),
        narrator: this.form.narrator.trim() || undefined,
        description: this.form.description.trim() || undefined,
        category: this.form.category.trim(),
        vipOnly: this.form.vipOnly,
        releaseStatus: this.form.releaseStatus,
        seriesId: this.form.seriesId || undefined,
        seriesOrder: this.form.seriesId && this.form.seriesOrder ? this.form.seriesOrder : undefined
      });
      this.message.set(`Created draft "${res.data.title}". Add chapters to submit for review.`);
      this.form = { title: '', author: '', narrator: '', description: '', category: 'Fiction', vipOnly: false, releaseStatus: 'ONGOING', seriesId: '', seriesOrder: null };
      this.selectedBook.set(res.data);
      await Promise.all([this.loadBooks(), this.loadSeries()]);
    } catch (err) {
      this.setErr(err);
    } finally {
      this.creating.set(false);
    }
  }

  async selectBook(bookId: string): Promise<void> {
    this.clearAlerts();
    try {
      const res = await this.api.getBookDetail(bookId);
      this.selectedBook.set(res.data);
      this.queuedChapters.set([]);
    } catch (err) {
      this.setErr(err);
    }
  }

  async onCoverSelected(event: Event, bookId: string): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    this.uploadingCover.set(true);
    this.clearAlerts();
    try {
      const res = await this.api.uploadBookCover(bookId, file);
      this.selectedBook.set(res.data);
      await this.loadBooks();
      this.message.set(`Cover image saved locally for "${res.data.title}".`);
    } catch (err) {
      this.setErr(err);
    } finally {
      this.uploadingCover.set(false);
    }
  }

  onFilesSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files || input.files.length === 0) {
      return;
    }
    const book = this.selectedBook();
    const existingMax = book?.chapters.reduce((max, c) => Math.max(max, c.chapterNumber), 0) ?? 0;
    const files = Array.from(input.files);
    const items: QueuedChapter[] = files.map((file, idx) => ({
      chapterNumber: existingMax + idx + 1,
      title: file.name.replace(/\.[^/.]+$/, '').replace(/[-_]+/g, ' '),
      file,
      durationSeconds: 300,
      vipOnly: book?.vipOnly ?? false
    }));
    this.queuedChapters.set(items);
    input.value = '';
  }

  async uploadQueuedChapters(): Promise<void> {
    const book = this.selectedBook();
    const queue = this.queuedChapters();
    if (!book || queue.length === 0) {
      return;
    }
    this.uploading.set(true);
    this.clearAlerts();
    try {
      const res = await this.api.bulkAddChapters(
        book.id,
        queue.map((item) => ({
          chapterNumber: item.chapterNumber,
          title: item.title.trim(),
          filename: item.file.name,
          contentType: item.file.type || 'audio/mpeg',
          durationSeconds: item.durationSeconds,
          fileSizeBytes: item.file.size,
          vipOnly: item.vipOnly
        }))
      );
      for (let i = 0; i < res.data.length; i++) {
        const ticket = res.data[i];
        const file = queue[i].file;
        await this.api.uploadFileToPresignedUrl(ticket.upload.uploadUrl, file, ticket.upload.contentType);
      }
      this.message.set(`Uploaded ${res.data.length} chapter(s) successfully.`);
      this.queuedChapters.set([]);
      await Promise.all([this.selectBook(book.id), this.loadBooks()]);
    } catch (err) {
      this.setErr(err);
    } finally {
      this.uploading.set(false);
    }
  }

  async removeChapter(bookId: string, chapterId: string): Promise<void> {
    this.clearAlerts();
    try {
      await this.api.deleteChapter(bookId, chapterId);
      await Promise.all([this.selectBook(bookId), this.loadBooks()]);
      this.message.set('Chapter deleted.');
    } catch (err) {
      this.setErr(err);
    }
  }

  async submitForReview(bookId: string): Promise<void> {
    this.clearAlerts();
    try {
      const res = await this.api.submitBookForReview(bookId);
      this.message.set(`"${res.data.title}" submitted for moderation review.`);
      if (this.selectedBook()?.id === bookId) {
        this.selectedBook.set(res.data);
      }
      await this.loadBooks();
    } catch (err) {
      this.setErr(err);
    }
  }

  async changeReleaseStatus(book: AudiobookSummary, releaseStatus: ReleaseStatus): Promise<void> {
    if (book.releaseStatus === releaseStatus) return;
    this.clearAlerts();
    try {
      const res = await this.api.updateReleaseStatus(book.id, releaseStatus);
      this.message.set(`Updated "${book.title}" release status to ${this.releaseLabel(releaseStatus)}.`);
      if (this.selectedBook()?.id === book.id) {
        this.selectedBook.set(res.data);
      }
      await this.loadBooks();
    } catch (err) {
      this.setErr(err);
    }
  }

  releaseLabel(status: ReleaseStatus): string {
    switch (status) {
      case 'COMPLETED': return 'Finished';
      case 'HIATUS': return 'Hiatus';
      default: return 'Releasing';
    }
  }

  statusBadge(status: string): string {
    switch (status) {
      case 'PUBLISHED': return 'badge-published';
      case 'PENDING_REVIEW': return 'badge-pending';
      case 'REJECTED': return 'badge-rejected';
      default: return 'badge-draft';
    }
  }

  formatDuration(seconds: number): string {
    const mins = Math.floor(seconds / 60);
    const secs = seconds % 60;
    return `${mins}m ${secs.toString().padStart(2, '0')}s`;
  }

  private clearAlerts(): void {
    this.error.set(null);
    this.message.set(null);
  }

  private setErr(err: unknown): void {
    const msg = (err as { error?: { message?: string }; message?: string })?.error?.message
      ?? (err as { message?: string })?.message
      ?? 'Request failed';
    this.error.set(msg);
  }
}
