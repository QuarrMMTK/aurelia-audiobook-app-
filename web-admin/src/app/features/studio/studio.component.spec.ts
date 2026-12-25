import { TestBed } from '@angular/core/testing';
import { StudioComponent } from './studio.component';
import { ApiService } from '../../core/api.service';

describe('StudioComponent', () => {
  const apiStub = {
    listStudioBooks: vi.fn().mockResolvedValue({ success: true, message: 'OK', data: [], timestamp: '' }),
    listStudioSeries: vi.fn().mockResolvedValue({ success: true, message: 'OK', data: [], timestamp: '' }),
    createSeries: vi.fn(),
    deleteSeries: vi.fn(),
    getStorageStatus: vi.fn().mockResolvedValue({
      success: true,
      message: 'OK',
      data: { r2Enabled: false, bucket: 'audiobook-media', mode: 'DEV_MOCK' },
      timestamp: ''
    }),
    createBook: vi.fn(),
    updateReleaseStatus: vi.fn(),
    getBookDetail: vi.fn(),
    bulkAddChapters: vi.fn(),
    uploadFileToPresignedUrl: vi.fn(),
    uploadBookCover: vi.fn(),
    deleteChapter: vi.fn(),
    submitBookForReview: vi.fn()
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [StudioComponent],
      providers: [{ provide: ApiService, useValue: apiStub }]
    }).compileComponents();
  });

  it('formats durations and maps status badges accurately', () => {
    const fixture = TestBed.createComponent(StudioComponent);
    const comp = fixture.componentInstance;

    expect(comp.formatDuration(0)).toBe('0m 00s');
    expect(comp.formatDuration(125)).toBe('2m 05s');
    expect(comp.statusBadge('PUBLISHED')).toBe('badge-published');
    expect(comp.statusBadge('PENDING_REVIEW')).toBe('badge-pending');
    expect(comp.statusBadge('REJECTED')).toBe('badge-rejected');
    expect(comp.statusBadge('DRAFT')).toBe('badge-draft');
  });

  it('queues multiple audio files with sequential chapter numbers', () => {
    const fixture = TestBed.createComponent(StudioComponent);
    const comp = fixture.componentInstance;
    comp.selectedBook.set({
      id: 'b-1', title: 'Sample', author: 'A', narrator: null, description: null,
      category: 'Fiction', language: 'en', coverUrl: null, status: 'DRAFT', releaseStatus: 'ONGOING',
      vipOnly: true, uploaderId: 'u-1', totalDurationSec: 300, chapterCount: 1,
      seriesId: null, seriesTitle: null, seriesOrder: null,
      reviewNote: null, favorited: false, publishedAt: null,
      createdAt: '', updatedAt: '',
      chapters: [{
        id: 'c-1', bookId: 'b-1', chapterNumber: 2, title: 'Ch 2',
        durationSeconds: 300, fileSizeBytes: 1000, vipOnly: true, locked: false, createdAt: ''
      }]
    });

    const f1 = new File(['abc'], 'chapter-three_intro.mp3', { type: 'audio/mpeg' });
    const f2 = new File(['def'], 'chapter-four.mp3', { type: 'audio/mpeg' });
    const fakeEvent = { target: { files: [f1, f2], value: 'fake' } } as unknown as Event;

    comp.onFilesSelected(fakeEvent);
    const queued = comp.queuedChapters();
    expect(queued.length).toBe(2);
    expect(queued[0].chapterNumber).toBe(3);
    expect(queued[0].title).toBe('chapter three intro');
    expect(queued[0].vipOnly).toBe(true);
    expect(queued[1].chapterNumber).toBe(4);
  });
});
