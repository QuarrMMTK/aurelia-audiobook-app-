package com.yourapp.audiobook.moderation;

import com.yourapp.audiobook.audit.AuditService;
import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.book.Audiobook;
import com.yourapp.audiobook.book.AudiobookRepository;
import com.yourapp.audiobook.book.BookDtos;
import com.yourapp.audiobook.book.BookService;
import com.yourapp.audiobook.book.BookStatus;
import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.common.SlugUtils;
import com.yourapp.audiobook.user.User;
import com.yourapp.audiobook.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ModerationService {

    private final AudiobookRepository audiobookRepository;
    private final ContentReportRepository reportRepository;
    private final UserRepository userRepository;
    private final BookService bookService;
    private final AuditService auditService;

    public ModerationService(
            AudiobookRepository audiobookRepository,
            ContentReportRepository reportRepository,
            UserRepository userRepository,
            BookService bookService,
            AuditService auditService
    ) {
        this.audiobookRepository = audiobookRepository;
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
        this.bookService = bookService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<BookDtos.AudiobookSummaryResponse> reviewQueue() {
        return audiobookRepository.findByStatusOrderByUpdatedAtAsc(BookStatus.PENDING_REVIEW)
                .stream()
                .map(bookService::toSummary)
                .toList();
    }

    @Transactional
    public BookDtos.AudiobookSummaryResponse approveBook(UUID bookId, ModerationDtos.ApproveBookRequest request, UserPrincipal actor) {
        Audiobook book = audiobookRepository.findById(bookId)
                .orElseThrow(() -> ApiException.notFound("Audiobook not found"));
        if (book.getStatus() != BookStatus.PENDING_REVIEW) {
            throw ApiException.badRequest("Only PENDING_REVIEW audiobooks can be approved");
        }
        book.setStatus(BookStatus.PUBLISHED);
        book.setReviewerId(actor.id());
        book.setReviewNote(SlugUtils.trimToNull(request != null ? request.note() : null));
        book.setPublishedAt(Instant.now());
        book = audiobookRepository.save(book);

        auditService.record(actor, "BOOK_APPROVED", "AUDIOBOOK", book.getId().toString(),
                "Approved and published: " + book.getTitle());
        return bookService.toSummary(book);
    }

    @Transactional
    public BookDtos.AudiobookSummaryResponse rejectBook(UUID bookId, ModerationDtos.RejectBookRequest request, UserPrincipal actor) {
        Audiobook book = audiobookRepository.findById(bookId)
                .orElseThrow(() -> ApiException.notFound("Audiobook not found"));
        if (book.getStatus() != BookStatus.PENDING_REVIEW) {
            throw ApiException.badRequest("Only PENDING_REVIEW audiobooks can be rejected");
        }
        book.setStatus(BookStatus.REJECTED);
        book.setReviewerId(actor.id());
        book.setReviewNote(request.reason().trim());
        book = audiobookRepository.save(book);

        auditService.record(actor, "BOOK_REJECTED", "AUDIOBOOK", book.getId().toString(),
                "Rejected: " + book.getTitle() + " (" + request.reason().trim() + ")");
        return bookService.toSummary(book);
    }

    @Transactional
    public ModerationDtos.ContentReportResponse createReport(ModerationDtos.CreateReportRequest request, UserPrincipal reporter) {
        Audiobook book = audiobookRepository.findById(request.bookId())
                .orElseThrow(() -> ApiException.notFound("Audiobook not found"));
        ContentReport report = new ContentReport(
                book.getId(),
                request.chapterId(),
                reporter.id(),
                request.reason().trim(),
                SlugUtils.trimToNull(request.details())
        );
        report = reportRepository.save(report);
        auditService.record(reporter, "REPORT_CREATED", "REPORT", report.getId().toString(),
                "Reported '" + book.getTitle() + "' for: " + report.getReason());
        return toResponse(report, book.getTitle(), reporter.email());
    }

    @Transactional(readOnly = true)
    public List<ModerationDtos.ContentReportResponse> listReports(String status) {
        List<ContentReport> reports = SlugUtils.trimToNull(status) == null
                ? reportRepository.findAllByOrderByCreatedAtDesc()
                : reportRepository.findByStatusOrderByCreatedAtDesc(status.trim().toUpperCase());

        Map<UUID, String> bookTitles = audiobookRepository.findAllById(
                reports.stream().map(ContentReport::getBookId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(Audiobook::getId, Audiobook::getTitle));

        Map<UUID, String> emails = userRepository.findAllById(
                reports.stream().map(ContentReport::getReporterId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(User::getId, User::getEmail));

        return reports.stream()
                .map(r -> toResponse(
                        r,
                        bookTitles.getOrDefault(r.getBookId(), "Unknown"),
                        emails.getOrDefault(r.getReporterId(), "unknown")
                ))
                .toList();
    }

    @Transactional
    public ModerationDtos.ContentReportResponse resolveReport(
            UUID reportId, ModerationDtos.ResolveReportRequest request, UserPrincipal actor
    ) {
        ContentReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> ApiException.notFound("Report not found"));
        report.setStatus(request.status());
        report.setResolvedById(actor.id());
        report.setResolutionNote(SlugUtils.trimToNull(request.resolutionNote()));
        report.setResolvedAt(Instant.now());
        report = reportRepository.save(report);

        auditService.record(actor, "REPORT_" + request.status(), "REPORT", report.getId().toString(),
                "Report marked " + request.status()
                        + (report.getResolutionNote() != null ? ": " + report.getResolutionNote() : ""));

        String bookTitle = audiobookRepository.findById(report.getBookId()).map(Audiobook::getTitle).orElse("Unknown");
        String reporterEmail = userRepository.findById(report.getReporterId()).map(User::getEmail).orElse("unknown");
        return toResponse(report, bookTitle, reporterEmail);
    }

    private ModerationDtos.ContentReportResponse toResponse(ContentReport report, String bookTitle, String reporterEmail) {
        return new ModerationDtos.ContentReportResponse(
                report.getId(),
                report.getBookId(),
                bookTitle,
                report.getChapterId(),
                report.getReporterId(),
                reporterEmail,
                report.getReason(),
                report.getDetails(),
                report.getStatus(),
                report.getResolvedById(),
                report.getResolutionNote(),
                report.getCreatedAt(),
                report.getResolvedAt()
        );
    }
}
