package com.yourapp.audiobook.book;

import com.yourapp.audiobook.audit.AuditService;
import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.common.SlugUtils;
import com.yourapp.audiobook.user.UserRole;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookSeriesService {

    private final BookSeriesRepository seriesRepository;
    private final AudiobookRepository audiobookRepository;
    private final BookService bookService;
    private final AuditService auditService;

    public BookSeriesService(
            BookSeriesRepository seriesRepository,
            AudiobookRepository audiobookRepository,
            BookService bookService,
            AuditService auditService
    ) {
        this.seriesRepository = seriesRepository;
        this.audiobookRepository = audiobookRepository;
        this.bookService = bookService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<BookDtos.SeriesSummaryResponse> listPublicSeries() {
        return seriesRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toSummary)
                .filter(s -> s.publishedBookCount() > 0)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BookDtos.SeriesSummaryResponse> listStudioSeries(UserPrincipal principal) {
        List<BookSeries> items = principal.hasRole(UserRole.SUPER_ADMIN)
                ? seriesRepository.findAllByOrderByCreatedAtDesc()
                : seriesRepository.findByUploaderIdOrderByCreatedAtDesc(principal.id());
        return items.stream().map(this::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public BookDtos.SeriesDetailResponse getSeriesDetail(UUID seriesId, UserPrincipal principal) {
        BookSeries series = seriesRepository.findById(seriesId)
                .orElseThrow(() -> ApiException.notFound("Series not found"));
        boolean privileged = principal != null && (
                principal.hasRole(UserRole.SUPER_ADMIN)
                        || principal.hasRole(UserRole.MODERATOR)
                        || series.getUploaderId().equals(principal.id())
        );

        List<Audiobook> books = privileged
                ? audiobookRepository.findBySeriesIdOrderBySeriesOrderAscCreatedAtAsc(seriesId)
                : audiobookRepository.findBySeriesIdAndStatusOrderBySeriesOrderAscCreatedAtAsc(seriesId, BookStatus.PUBLISHED);

        if (!privileged && books.isEmpty()) {
            throw ApiException.notFound("Series not found");
        }

        List<BookDtos.AudiobookSummaryResponse> bookResponses = books.stream()
                .map(bookService::toSummary)
                .toList();

        return new BookDtos.SeriesDetailResponse(
                series.getId(),
                series.getTitle(),
                series.getDescription(),
                series.getCoverUrl(),
                series.getUploaderId(),
                series.getCreatedAt(),
                series.getUpdatedAt(),
                bookResponses
        );
    }

    @Transactional
    public BookDtos.SeriesSummaryResponse createSeries(BookDtos.CreateSeriesRequest request, UserPrincipal principal) {
        BookSeries series = new BookSeries(
                request.title().trim(),
                SlugUtils.trimToNull(request.description()),
                SlugUtils.trimToNull(request.coverUrl()),
                principal.id()
        );
        series = seriesRepository.save(series);
        auditService.record(principal, "SERIES_CREATED", "SERIES", series.getId().toString(),
                "Created series: " + series.getTitle());
        return toSummary(series);
    }

    @Transactional
    public BookDtos.SeriesSummaryResponse updateSeries(
            UUID seriesId, BookDtos.UpdateSeriesRequest request, UserPrincipal principal
    ) {
        BookSeries series = requireOwnedSeries(seriesId, principal);
        series.setTitle(request.title().trim());
        series.setDescription(SlugUtils.trimToNull(request.description()));
        series.setCoverUrl(SlugUtils.trimToNull(request.coverUrl()));
        series = seriesRepository.save(series);
        auditService.record(principal, "SERIES_UPDATED", "SERIES", series.getId().toString(),
                "Updated series: " + series.getTitle());
        return toSummary(series);
    }

    @Transactional
    public void deleteSeries(UUID seriesId, UserPrincipal principal) {
        BookSeries series = requireOwnedSeries(seriesId, principal);
        // Detach books cleanly so standalone audiobooks are preserved
        List<Audiobook> books = audiobookRepository.findBySeriesIdOrderBySeriesOrderAscCreatedAtAsc(seriesId);
        for (Audiobook book : books) {
            book.setSeriesId(null);
            book.setSeriesOrder(null);
        }
        audiobookRepository.saveAll(books);
        seriesRepository.delete(series);
        auditService.record(principal, "SERIES_DELETED", "SERIES", seriesId.toString(),
                "Deleted series '" + series.getTitle() + "' and detached " + books.size() + " book(s)");
    }

    private BookSeries requireOwnedSeries(UUID seriesId, UserPrincipal principal) {
        BookSeries series = seriesRepository.findById(seriesId)
                .orElseThrow(() -> ApiException.notFound("Series not found"));
        if (!series.getUploaderId().equals(principal.id()) && !principal.hasRole(UserRole.SUPER_ADMIN)) {
            throw ApiException.forbidden("You do not own this series");
        }
        return series;
    }

    private BookDtos.SeriesSummaryResponse toSummary(BookSeries series) {
        int total = Math.toIntExact(audiobookRepository.countBySeriesId(series.getId()));
        int published = Math.toIntExact(audiobookRepository.countBySeriesIdAndStatus(series.getId(), BookStatus.PUBLISHED));
        return new BookDtos.SeriesSummaryResponse(
                series.getId(),
                series.getTitle(),
                series.getDescription(),
                series.getCoverUrl(),
                series.getUploaderId(),
                total,
                published,
                series.getCreatedAt(),
                series.getUpdatedAt()
        );
    }
}
