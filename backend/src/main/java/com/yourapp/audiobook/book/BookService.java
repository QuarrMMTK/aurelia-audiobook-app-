package com.yourapp.audiobook.book;

import com.yourapp.audiobook.audit.AuditService;
import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.common.PageResponse;
import com.yourapp.audiobook.common.SlugUtils;
import com.yourapp.audiobook.storage.R2StorageService;
import com.yourapp.audiobook.storage.StorageDtos;
import com.yourapp.audiobook.user.UserFavoriteRepository;
import com.yourapp.audiobook.user.UserRole;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookService {

    private final AudiobookRepository audiobookRepository;
    private final ChapterRepository chapterRepository;
    private final BookSeriesRepository seriesRepository;
    private final UserFavoriteRepository favoriteRepository;
    private final R2StorageService storageService;
    private final AuditService auditService;

    public BookService(
            AudiobookRepository audiobookRepository,
            ChapterRepository chapterRepository,
            BookSeriesRepository seriesRepository,
            UserFavoriteRepository favoriteRepository,
            R2StorageService storageService,
            AuditService auditService
    ) {
        this.audiobookRepository = audiobookRepository;
        this.chapterRepository = chapterRepository;
        this.seriesRepository = seriesRepository;
        this.favoriteRepository = favoriteRepository;
        this.storageService = storageService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<BookDtos.AudiobookSummaryResponse> listPublished(
            String category, Boolean vipOnly, ReleaseStatus releaseStatus, String q, int page, int size
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        Page<BookDtos.AudiobookSummaryResponse> result = audiobookRepository.searchPublished(
                SlugUtils.trimToNull(category),
                vipOnly,
                releaseStatus,
                SlugUtils.trimToNull(q),
                PageRequest.of(safePage, safeSize)
        ).map(this::toSummary);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public List<BookDtos.AudiobookSummaryResponse> newReleases() {
        return audiobookRepository.findTop10ByStatusOrderByPublishedAtDescCreatedAtDesc(BookStatus.PUBLISHED)
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BookDtos.AudiobookSummaryResponse> vipPicks() {
        return audiobookRepository.findTop10ByStatusAndVipOnlyTrueOrderByPublishedAtDescCreatedAtDesc(BookStatus.PUBLISHED)
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public BookDtos.AudiobookDetailResponse getBookDetail(UUID bookId, UserPrincipal principal) {
        Audiobook book = audiobookRepository.findById(bookId)
                .orElseThrow(() -> ApiException.notFound("Audiobook not found"));
        boolean privileged = isPrivilegedForBook(principal, book);
        if (book.getStatus() != BookStatus.PUBLISHED && !privileged) {
            throw ApiException.notFound("Audiobook not found");
        }

        boolean canAccessVip = principal != null && (principal.vipActive() || privileged);
        boolean favorited = principal != null && favoriteRepository.existsByUserIdAndBookId(principal.id(), bookId);

        List<BookDtos.ChapterResponse> chapters = chapterRepository.findByBookIdOrderByChapterNumberAsc(bookId)
                .stream()
                .map(ch -> BookDtos.ChapterResponse.from(ch, (ch.isVipOnly() || book.isVipOnly()) && !canAccessVip))
                .toList();

        String seriesTitle = resolveSeriesTitle(book.getSeriesId());

        return new BookDtos.AudiobookDetailResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getNarrator(),
                book.getDescription(),
                book.getCategory(),
                book.getLanguage(),
                book.getCoverUrl(),
                book.getStatus(),
                book.getReleaseStatus(),
                book.isVipOnly(),
                book.getUploaderId(),
                book.getTotalDurationSec(),
                book.getSeriesId(),
                seriesTitle,
                book.getSeriesOrder(),
                book.getReviewNote(),
                favorited,
                book.getPublishedAt(),
                book.getCreatedAt(),
                book.getUpdatedAt(),
                chapters
        );
    }

    @Transactional(readOnly = true)
    public StorageDtos.StreamUrlResponse getChapterStreamUrl(UUID chapterId, UserPrincipal principal) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> ApiException.notFound("Chapter not found"));
        Audiobook book = audiobookRepository.findById(chapter.getBookId())
                .orElseThrow(() -> ApiException.notFound("Audiobook not found"));

        boolean privileged = isPrivilegedForBook(principal, book);
        if (book.getStatus() != BookStatus.PUBLISHED && !privileged) {
            throw ApiException.forbidden("This audiobook is not published yet");
        }
        boolean requiresVip = book.isVipOnly() || chapter.isVipOnly();
        if (requiresVip && !principal.vipActive() && !privileged) {
            throw ApiException.forbidden("VIP subscription required to stream this chapter");
        }

        R2StorageService.StreamUrlResult signed = storageService.createPresignedStream(chapter.getAudioObjectKey());
        return new StorageDtos.StreamUrlResponse(
                chapter.getId(),
                book.getId(),
                chapter.getTitle(),
                chapter.getDurationSeconds(),
                signed.url(),
                signed.expiresAt(),
                signed.mode()
        );
    }

    @Transactional(readOnly = true)
    public List<BookDtos.AudiobookSummaryResponse> listStudioBooks(UserPrincipal principal) {
        List<Audiobook> books = principal.hasRole(UserRole.SUPER_ADMIN)
                ? audiobookRepository.findAllByOrderByUpdatedAtDesc()
                : audiobookRepository.findByUploaderIdOrderByUpdatedAtDesc(principal.id());
        return books.stream().map(this::toSummary).toList();
    }

    @Transactional
    public BookDtos.AudiobookDetailResponse createBook(BookDtos.CreateBookRequest request, UserPrincipal principal) {
        Audiobook book = new Audiobook(
                request.title().trim(),
                request.author().trim(),
                SlugUtils.trimToNull(request.narrator()),
                SlugUtils.trimToNull(request.description()),
                request.category().trim(),
                request.language(),
                request.vipOnly(),
                principal.id()
        );
        book.setReleaseStatus(request.releaseStatus());
        if (SlugUtils.trimToNull(request.coverObjectKey()) != null) {
            String key = request.coverObjectKey().trim();
            book.setCoverObjectKey(key);
            book.setCoverUrl(storageService.buildPublicUrl(key));
        } else if (SlugUtils.trimToNull(request.coverUrl()) != null) {
            book.setCoverUrl(request.coverUrl().trim());
        }
        applySeriesAssignment(book, request.seriesId(), request.seriesOrder(), principal, null);
        book = audiobookRepository.save(book);
        auditService.record(principal, "BOOK_CREATED", "AUDIOBOOK", book.getId().toString(),
                "Created draft audiobook: " + book.getTitle());
        return getBookDetail(book.getId(), principal);
    }

    @Transactional
    public BookDtos.AudiobookDetailResponse updateBook(
            UUID bookId, BookDtos.UpdateBookRequest request, UserPrincipal principal
    ) {
        Audiobook book = requireOwnedBook(bookId, principal);
        if (book.getStatus() == BookStatus.PUBLISHED && !principal.hasRole(UserRole.SUPER_ADMIN)) {
            throw ApiException.badRequest("Published books must be edited by a Super Admin");
        }
        book.setTitle(request.title().trim());
        book.setAuthor(request.author().trim());
        book.setNarrator(SlugUtils.trimToNull(request.narrator()));
        book.setDescription(SlugUtils.trimToNull(request.description()));
        book.setCategory(request.category().trim());
        if (SlugUtils.trimToNull(request.language()) != null) {
            book.setLanguage(request.language().trim());
        }
        book.setVipOnly(request.vipOnly());
        if (request.releaseStatus() != null) {
            book.setReleaseStatus(request.releaseStatus());
        }
        if (SlugUtils.trimToNull(request.coverObjectKey()) != null) {
            String key = request.coverObjectKey().trim();
            book.setCoverObjectKey(key);
            book.setCoverUrl(storageService.buildPublicUrl(key));
        } else if (SlugUtils.trimToNull(request.coverUrl()) != null) {
            book.setCoverUrl(request.coverUrl().trim());
        }
        applySeriesAssignment(book, request.seriesId(), request.seriesOrder(), principal, book.getId());
        audiobookRepository.save(book);
        auditService.record(principal, "BOOK_UPDATED", "AUDIOBOOK", book.getId().toString(),
                "Updated audiobook: " + book.getTitle());
        return getBookDetail(book.getId(), principal);
    }

    @Transactional
    public BookDtos.AudiobookDetailResponse updateReleaseStatus(
            UUID bookId, BookDtos.UpdateReleaseStatusRequest request, UserPrincipal principal
    ) {
        Audiobook book = requireOwnedBook(bookId, principal);
        ReleaseStatus previous = book.getReleaseStatus();
        book.setReleaseStatus(request.releaseStatus());
        audiobookRepository.save(book);
        auditService.record(principal, "BOOK_RELEASE_STATUS_CHANGED", "AUDIOBOOK", book.getId().toString(),
                "Changed release status for " + book.getTitle() + " from " + previous + " to " + request.releaseStatus());
        return getBookDetail(book.getId(), principal);
    }

    @Transactional
    public BookDtos.ChapterUploadTicketResponse addChapter(
            UUID bookId, BookDtos.CreateChapterRequest request, UserPrincipal principal
    ) {
        Audiobook book = requireOwnedBook(bookId, principal);
        if (chapterRepository.existsByBookIdAndChapterNumber(bookId, request.chapterNumber())) {
            throw ApiException.conflict("Chapter number " + request.chapterNumber() + " already exists");
        }
        BookDtos.ChapterUploadTicketResponse ticket = createChapterWithTicket(book, request);
        recalculateDuration(book);
        auditService.record(principal, "CHAPTER_ADDED", "CHAPTER", ticket.chapter().id().toString(),
                "Added chapter #" + request.chapterNumber() + " to " + book.getTitle());
        return ticket;
    }

    @Transactional
    public List<BookDtos.ChapterUploadTicketResponse> addChaptersBulk(
            UUID bookId, BookDtos.BulkChaptersRequest request, UserPrincipal principal
    ) {
        Audiobook book = requireOwnedBook(bookId, principal);
        Set<Integer> seenNumbers = new HashSet<>();
        for (BookDtos.CreateChapterRequest item : request.chapters()) {
            if (!seenNumbers.add(item.chapterNumber())) {
                throw ApiException.badRequest("Duplicate chapter number in request: " + item.chapterNumber());
            }
            if (chapterRepository.existsByBookIdAndChapterNumber(bookId, item.chapterNumber())) {
                throw ApiException.conflict("Chapter number " + item.chapterNumber() + " already exists");
            }
        }
        List<BookDtos.ChapterUploadTicketResponse> tickets = new ArrayList<>();
        for (BookDtos.CreateChapterRequest item : request.chapters()) {
            tickets.add(createChapterWithTicket(book, item));
        }
        recalculateDuration(book);
        auditService.record(principal, "CHAPTERS_BULK_ADDED", "AUDIOBOOK", book.getId().toString(),
                "Added " + tickets.size() + " chapters to " + book.getTitle());
        return tickets;
    }

    @Transactional
    public void deleteChapter(UUID bookId, UUID chapterId, UserPrincipal principal) {
        Audiobook book = requireOwnedBook(bookId, principal);
        Chapter chapter = chapterRepository.findByIdAndBookId(chapterId, bookId)
                .orElseThrow(() -> ApiException.notFound("Chapter not found"));
        chapterRepository.delete(chapter);
        recalculateDuration(book);
        auditService.record(principal, "CHAPTER_DELETED", "CHAPTER", chapterId.toString(),
                "Deleted chapter #" + chapter.getChapterNumber() + " from " + book.getTitle());
    }

    @Transactional
    public BookDtos.AudiobookDetailResponse submitForReview(UUID bookId, UserPrincipal principal) {
        Audiobook book = requireOwnedBook(bookId, principal);
        if (book.getStatus() != BookStatus.DRAFT && book.getStatus() != BookStatus.REJECTED) {
            throw ApiException.badRequest("Only DRAFT or REJECTED books can be submitted for review");
        }
        if (chapterRepository.countByBookId(bookId) == 0) {
            throw ApiException.badRequest("Add at least one chapter before submitting for review");
        }
        book.setStatus(BookStatus.PENDING_REVIEW);
        book.setReviewNote(null);
        audiobookRepository.save(book);
        auditService.record(principal, "BOOK_SUBMITTED", "AUDIOBOOK", book.getId().toString(),
                "Submitted for moderation review: " + book.getTitle());
        return getBookDetail(book.getId(), principal);
    }

    public BookDtos.AudiobookSummaryResponse toSummary(Audiobook book) {
        int count = Math.toIntExact(chapterRepository.countByBookId(book.getId()));
        return BookDtos.AudiobookSummaryResponse.from(book, count, resolveSeriesTitle(book.getSeriesId()));
    }

    private String resolveSeriesTitle(UUID seriesId) {
        if (seriesId == null) {
            return null;
        }
        return seriesRepository.findById(seriesId).map(BookSeries::getTitle).orElse(null);
    }

    private void applySeriesAssignment(
            Audiobook book, UUID seriesId, Integer seriesOrder, UserPrincipal principal, UUID existingBookId
    ) {
        if (seriesId == null) {
            book.setSeriesId(null);
            book.setSeriesOrder(null);
            return;
        }
        BookSeries series = seriesRepository.findById(seriesId)
                .orElseThrow(() -> ApiException.notFound("Series not found"));
        if (!series.getUploaderId().equals(principal.id()) && !principal.hasRole(UserRole.SUPER_ADMIN)) {
            throw ApiException.forbidden("You do not own this series");
        }
        if (seriesOrder != null) {
            boolean collision = existingBookId == null
                    ? audiobookRepository.existsBySeriesIdAndSeriesOrder(seriesId, seriesOrder)
                    : audiobookRepository.existsBySeriesIdAndSeriesOrderAndIdNot(seriesId, seriesOrder, existingBookId);
            if (collision) {
                throw ApiException.conflict("Book order #" + seriesOrder + " already exists in series '" + series.getTitle() + "'");
            }
        }
        book.setSeriesId(seriesId);
        book.setSeriesOrder(seriesOrder);
    }

    private BookDtos.ChapterUploadTicketResponse createChapterWithTicket(
            Audiobook book, BookDtos.CreateChapterRequest request
    ) {
        StorageDtos.PresignUploadResponse upload = storageService.createPresignedUpload(
                book.getId(),
                StorageDtos.UploadKind.CHAPTER_AUDIO,
                request.filename(),
                request.contentType()
        );
        Chapter chapter = new Chapter(
                book.getId(),
                request.chapterNumber(),
                request.title().trim(),
                upload.objectKey(),
                upload.contentType(),
                request.durationSeconds(),
                request.fileSizeBytes(),
                request.vipOnly() || book.isVipOnly()
        );
        chapter = chapterRepository.save(chapter);
        return new BookDtos.ChapterUploadTicketResponse(BookDtos.ChapterResponse.from(chapter, false), upload);
    }

    private void recalculateDuration(Audiobook book) {
        int total = chapterRepository.findByBookIdOrderByChapterNumberAsc(book.getId())
                .stream()
                .mapToInt(Chapter::getDurationSeconds)
                .sum();
        book.setTotalDurationSec(total);
        audiobookRepository.save(book);
    }

    private Audiobook requireOwnedBook(UUID bookId, UserPrincipal principal) {
        Audiobook book = audiobookRepository.findById(bookId)
                .orElseThrow(() -> ApiException.notFound("Audiobook not found"));
        if (!book.getUploaderId().equals(principal.id()) && !principal.hasRole(UserRole.SUPER_ADMIN)) {
            throw ApiException.forbidden("You do not own this audiobook");
        }
        return book;
    }

    private boolean isPrivilegedForBook(UserPrincipal principal, Audiobook book) {
        if (principal == null) {
            return false;
        }
        return principal.hasRole(UserRole.SUPER_ADMIN)
                || principal.hasRole(UserRole.MODERATOR)
                || book.getUploaderId().equals(principal.id());
    }
}
