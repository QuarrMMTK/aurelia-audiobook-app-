package com.yourapp.audiobook.playback;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.book.Audiobook;
import com.yourapp.audiobook.book.AudiobookRepository;
import com.yourapp.audiobook.book.Chapter;
import com.yourapp.audiobook.book.ChapterRepository;
import com.yourapp.audiobook.common.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlaybackService {

    private final PlaybackProgressRepository progressRepository;
    private final AudiobookRepository audiobookRepository;
    private final ChapterRepository chapterRepository;

    public PlaybackService(
            PlaybackProgressRepository progressRepository,
            AudiobookRepository audiobookRepository,
            ChapterRepository chapterRepository
    ) {
        this.progressRepository = progressRepository;
        this.audiobookRepository = audiobookRepository;
        this.chapterRepository = chapterRepository;
    }

    @Transactional
    public PlaybackDtos.PlaybackProgressResponse syncProgress(
            PlaybackDtos.SyncProgressRequest request, UserPrincipal principal
    ) {
        Audiobook book = audiobookRepository.findById(request.bookId())
                .orElseThrow(() -> ApiException.notFound("Audiobook not found"));
        Chapter chapter = chapterRepository.findByIdAndBookId(request.chapterId(), request.bookId())
                .orElseThrow(() -> ApiException.notFound("Chapter not found for this audiobook"));

        int effectiveDuration = request.durationSeconds() > 0 ? request.durationSeconds() : chapter.getDurationSeconds();
        int clampedPosition = effectiveDuration > 0
                ? Math.min(request.positionSeconds(), effectiveDuration)
                : request.positionSeconds();

        PlaybackProgress progress = progressRepository.findByUserIdAndBookId(principal.id(), book.getId())
                .orElseGet(() -> new PlaybackProgress(
                        principal.id(), book.getId(), chapter.getId(), clampedPosition, effectiveDuration, request.completed()
                ));
        progress.setChapterId(chapter.getId());
        progress.setPositionSeconds(clampedPosition);
        progress.setDurationSeconds(effectiveDuration);
        progress.setCompleted(request.completed());
        progress.setLastPlayedAt(Instant.now());
        progress = progressRepository.save(progress);

        return toResponse(progress, book, chapter);
    }

    @Transactional(readOnly = true)
    public List<PlaybackDtos.PlaybackProgressResponse> continueListening(UserPrincipal principal) {
        return mapList(progressRepository.findTop10ByUserIdAndCompletedFalseOrderByLastPlayedAtDesc(principal.id()));
    }

    @Transactional(readOnly = true)
    public List<PlaybackDtos.PlaybackProgressResponse> history(UserPrincipal principal) {
        return mapList(progressRepository.findByUserIdOrderByLastPlayedAtDesc(principal.id()));
    }

    @Transactional(readOnly = true)
    public Optional<PlaybackDtos.PlaybackProgressResponse> getBookProgress(UUID bookId, UserPrincipal principal) {
        return progressRepository.findByUserIdAndBookId(principal.id(), bookId)
                .flatMap(progress -> {
                    Optional<Audiobook> bookOpt = audiobookRepository.findById(progress.getBookId());
                    Optional<Chapter> chOpt = chapterRepository.findById(progress.getChapterId());
                    if (bookOpt.isEmpty() || chOpt.isEmpty()) {
                        return Optional.empty();
                    }
                    return Optional.of(toResponse(progress, bookOpt.get(), chOpt.get()));
                });
    }

    private List<PlaybackDtos.PlaybackProgressResponse> mapList(List<PlaybackProgress> items) {
        return items.stream()
                .map(p -> {
                    Optional<Audiobook> book = audiobookRepository.findById(p.getBookId());
                    Optional<Chapter> chapter = chapterRepository.findById(p.getChapterId());
                    if (book.isEmpty() || chapter.isEmpty()) {
                        return null;
                    }
                    return toResponse(p, book.get(), chapter.get());
                })
                .filter(item -> item != null)
                .toList();
    }

    private PlaybackDtos.PlaybackProgressResponse toResponse(PlaybackProgress p, Audiobook book, Chapter chapter) {
        return new PlaybackDtos.PlaybackProgressResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getCoverUrl(),
                chapter.getId(),
                chapter.getChapterNumber(),
                chapter.getTitle(),
                p.getPositionSeconds(),
                p.getDurationSeconds(),
                p.isCompleted(),
                p.getLastPlayedAt()
        );
    }
}
