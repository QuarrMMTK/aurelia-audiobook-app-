import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../core/api_client.dart';
import '../../core/constants.dart';
import '../../core/glass_widgets.dart';
import '../../core/models.dart';
import '../../core/theme.dart';
import '../../services/audio_player_handler.dart';
import '../player/player_screen.dart';

class BookDetailScreen extends StatefulWidget {
  final String bookId;

  const BookDetailScreen({super.key, required this.bookId});

  @override
  State<BookDetailScreen> createState() => _BookDetailScreenState();
}

class _BookDetailScreenState extends State<BookDetailScreen> {
  AudiobookDetail? _book;
  BookSeriesDetail? _series;
  PlaybackProgressItem? _progress;
  bool _loading = true;
  bool _favorited = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    final api = context.read<ApiClient>();
    try {
      final book = await api.getBookDetail(widget.bookId);
      final progress = await api.getBookProgress(widget.bookId);
      BookSeriesDetail? series;
      if (book.seriesId != null) {
        try {
          series = await api.getSeriesDetail(book.seriesId!);
        } catch (_) {
          // Optional series list shouldn't block book detail rendering
        }
      }
      if (!mounted) return;
      setState(() {
        _book = book;
        _series = series;
        _favorited = book.favorited;
        _progress = progress;
      });
    } catch (err) {
      if (!mounted) return;
      setState(() => _error = api.extractError(err));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _toggleFavorite() async {
    final api = context.read<ApiClient>();
    final book = _book;
    if (book == null) return;
    try {
      if (_favorited) {
        await api.removeFavorite(book.id);
      } else {
        await api.addFavorite(book.id);
      }
      if (mounted) setState(() => _favorited = !_favorited);
    } catch (err) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(api.extractError(err))),
        );
      }
    }
  }

  Future<void> _playChapter(ChapterModel chapter,
      {Duration startAt = Duration.zero}) async {
    final book = _book;
    if (book == null) return;
    if (chapter.locked) {
      showDialog<void>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: const Row(
            children: [
              Icon(Icons.lock_rounded, color: AppTheme.vipGold),
              SizedBox(width: 8),
              Text('VIP Chapter'),
            ],
          ),
          content: const Text(
            'This chapter is exclusive to VIP members. Ask an administrator to grant VIP access or upgrade your account.',
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(ctx).pop(),
              child: const Text('Close'),
            ),
          ],
        ),
      );
      return;
    }

    final api = context.read<ApiClient>();
    final handler = context.read<AudiobookPlayerHandler>();
    try {
      final ticket = await api.getChapterStream(chapter.id);
      await handler.loadAndPlay(
        bookId: book.id,
        chapterId: chapter.id,
        title: chapter.title,
        albumTitle: book.title,
        author: book.author,
        streamUrl: ticket.streamUrl,
        coverUrl: AppConstants.resolveMediaUrl(book.coverUrl),
        duration: Duration(seconds: ticket.durationSeconds),
        initialPosition: startAt,
      );
      if (!mounted) return;
      Navigator.of(context).push(
        MaterialPageRoute(builder: (_) => const PlayerScreen()),
      );
    } catch (err) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(api.extractError(err))),
      );
    }
  }

  Future<void> _reportBook() async {
    final book = _book;
    if (book == null) return;
    final ctrl = TextEditingController();
    final reason = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Report Issue'),
        content: TextField(
          controller: ctrl,
          decoration: const InputDecoration(
            hintText: 'e.g. Audio glitch, wrong chapter order',
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(),
            child: const Text('Cancel'),
          ),
          ElevatedButton(
            onPressed: () => Navigator.of(ctx).pop(ctrl.text.trim()),
            child: const Text('Submit'),
          ),
        ],
      ),
    );
    if (reason == null || reason.isEmpty || !mounted) return;
    final api = context.read<ApiClient>();
    try {
      await api.reportIssue(bookId: book.id, reason: reason);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Report submitted to moderation.')),
        );
      }
    } catch (err) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(api.extractError(err))),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final book = _book;

    return Scaffold(
      backgroundColor: AppTheme.bgDeep,
      body: LiquidGlassBackground(
        variant: LiquidBackdropVariant.home,
        child: SafeArea(
          child: Column(
            children: [
              // Translucent frosted top bar
              Padding(
                padding: const EdgeInsets.fromLTRB(18, 10, 18, 8),
                child: Row(
                  children: [
                    LiquidGlassIconButton(
                      icon: Icons.arrow_back_ios_new_rounded,
                      iconSize: 18,
                      tooltip: 'Back',
                      onPressed: () => Navigator.of(context).pop(),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: Text(
                        book?.title ?? 'Audiobook',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(
                          fontSize: 16,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                    if (book != null) ...[
                      LiquidGlassIconButton(
                        icon: _favorited
                            ? Icons.favorite_rounded
                            : Icons.favorite_border_rounded,
                        iconColor: _favorited
                            ? const Color(0xFFFF6BA8)
                            : Colors.white,
                        tooltip: 'Favorite',
                        onPressed: _toggleFavorite,
                      ),
                      const SizedBox(width: 8),
                      LiquidGlassIconButton(
                        icon: Icons.flag_outlined,
                        tooltip: 'Report issue',
                        onPressed: _reportBook,
                      ),
                    ],
                  ],
                ),
              ),
              Expanded(
                child: _loading
                    ? const Center(child: CircularProgressIndicator())
                    : _error != null || book == null
                        ? Center(
                            child: Padding(
                              padding: const EdgeInsets.all(24),
                              child: LiquidGlassCard(
                                padding: const EdgeInsets.all(20),
                                child: Text(
                                  _error ?? 'Book not found',
                                  textAlign: TextAlign.center,
                                ),
                              ),
                            ),
                          )
                        : ListView(
                            padding: const EdgeInsets.fromLTRB(20, 8, 20, 28),
                            children: [
                              // Hero glass card
                              LiquidGlassCard(
                                borderRadius: 26,
                                padding: const EdgeInsets.all(16),
                                child: Row(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    CoverArtBox(
                                      coverUrl: book.coverUrl,
                                      width: 112,
                                      height: 158,
                                      borderRadius: 18,
                                      showVipBadge: book.vipOnly,
                                    ),
                                    const SizedBox(width: 16),
                                    Expanded(
                                      child: Column(
                                        crossAxisAlignment:
                                            CrossAxisAlignment.start,
                                        children: [
                                          Text(
                                            book.title,
                                            style: const TextStyle(
                                              fontSize: 20,
                                              fontWeight: FontWeight.w800,
                                              letterSpacing: -0.3,
                                            ),
                                          ),
                                          const SizedBox(height: 5),
                                          Text(
                                            book.author,
                                            style: const TextStyle(
                                              color: AppTheme.textSecondary,
                                              fontSize: 13.5,
                                            ),
                                          ),
                                          if (book.narrator != null) ...[
                                            const SizedBox(height: 2),
                                            Text(
                                              'Narrated by ${book.narrator}',
                                              style: const TextStyle(
                                                color: AppTheme.textMuted,
                                                fontSize: 12,
                                              ),
                                            ),
                                          ],
                                          const SizedBox(height: 10),
                                          Wrap(
                                            spacing: 6,
                                            runSpacing: 6,
                                            children: [
                                              LiquidReleaseStatusBadge(
                                                releaseStatus:
                                                    book.releaseStatus,
                                              ),
                                              LiquidEpisodeCountBadge(
                                                count: book.chapters.length,
                                                includeReleased: true,
                                              ),
                                              _MetaChip(label: book.category),
                                              if (book.seriesTitle != null)
                                                _MetaChip(
                                                  icon: Icons
                                                      .collections_bookmark_rounded,
                                                  label: book.seriesOrder != null
                                                      ? '${book.seriesTitle} · Book ${book.seriesOrder}'
                                                      : book.seriesTitle!,
                                                ),
                                              if (book.vipOnly)
                                                const LiquidVipBadge(),
                                            ],
                                          ),
                                          const SizedBox(height: 10),
                                          Text(
                                            'Total: ${formatDuration(Duration(seconds: book.totalDurationSec))}',
                                            style: const TextStyle(
                                              color: AppTheme.textMuted,
                                              fontSize: 12,
                                            ),
                                          ),
                                        ],
                                      ),
                                    ),
                                  ],
                                ),
                              ),
                              const SizedBox(height: 16),
                              if (book.chapters.isNotEmpty)
                                DecoratedBox(
                                  decoration: BoxDecoration(
                                    gradient: AppTheme.primaryGradient,
                                    borderRadius: BorderRadius.circular(18),
                                    border: Border.all(
                                      color:
                                          Colors.white.withValues(alpha: 0.50),
                                    ),
                                    boxShadow: [
                                      BoxShadow(
                                        color: AppTheme.primary
                                            .withValues(alpha: 0.45),
                                        blurRadius: 18,
                                        offset: const Offset(0, 6),
                                      ),
                                    ],
                                  ),
                                  child: ElevatedButton.icon(
                                    style: ElevatedButton.styleFrom(
                                      backgroundColor: Colors.transparent,
                                      shadowColor: Colors.transparent,
                                      padding: const EdgeInsets.symmetric(
                                        vertical: 15,
                                      ),
                                    ),
                                    icon: const Icon(Icons.play_arrow_rounded,
                                        size: 24),
                                    label: Text(
                                      _progress != null && !_progress!.completed
                                          ? 'Resume Ch ${_progress!.chapterNumber} (${formatDuration(Duration(seconds: _progress!.positionSeconds))})'
                                          : 'Start Listening',
                                    ),
                                    onPressed: () {
                                      if (_progress != null &&
                                          !_progress!.completed) {
                                        final match = book.chapters.firstWhere(
                                          (c) => c.id == _progress!.chapterId,
                                          orElse: () => book.chapters.first,
                                        );
                                        _playChapter(
                                          match,
                                          startAt: Duration(
                                              seconds:
                                                  _progress!.positionSeconds),
                                        );
                                      } else {
                                        _playChapter(book.chapters.first);
                                      }
                                    },
                                  ),
                                ),
                              if (book.description != null &&
                                  book.description!.isNotEmpty) ...[
                                const SizedBox(height: 18),
                                LiquidGlassCard(
                                  borderRadius: 20,
                                  padding: const EdgeInsets.all(16),
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      const Text(
                                        'Summary',
                                        style: TextStyle(
                                          fontSize: 16,
                                          fontWeight: FontWeight.w700,
                                        ),
                                      ),
                                      const SizedBox(height: 6),
                                      Text(
                                        book.description!,
                                        style: const TextStyle(
                                          color: AppTheme.textSecondary,
                                          height: 1.5,
                                          fontSize: 13.5,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                              ],
                              const SizedBox(height: 22),
                              Text(
                                'Released Episodes (${book.chapters.length})',
                                style: const TextStyle(
                                  fontSize: 18,
                                  fontWeight: FontWeight.w700,
                                ),
                              ),
                              const SizedBox(height: 10),
                              ...book.chapters.map(
                                (chapter) => LiquidGlassCard(
                                  margin: const EdgeInsets.only(bottom: 10),
                                  borderRadius: 18,
                                  padding: const EdgeInsets.symmetric(
                                    horizontal: 12,
                                    vertical: 10,
                                  ),
                                  onTap: () => _playChapter(chapter),
                                  child: Row(
                                    children: [
                                      Container(
                                        width: 40,
                                        height: 40,
                                        decoration: BoxDecoration(
                                          shape: BoxShape.circle,
                                          color: chapter.locked
                                              ? AppTheme.vipGold
                                                  .withValues(alpha: 0.22)
                                              : Colors.white
                                                  .withValues(alpha: 0.20),
                                          border: Border.all(
                                            color: chapter.locked
                                                ? AppTheme.vipGold
                                                    .withValues(alpha: 0.65)
                                                : Colors.white
                                                    .withValues(alpha: 0.45),
                                          ),
                                        ),
                                        child: Center(
                                          child: chapter.locked
                                              ? const Icon(
                                                  Icons.lock_rounded,
                                                  color: Color(0xFFFDE68A),
                                                  size: 18,
                                                )
                                              : Text(
                                                  '${chapter.chapterNumber}',
                                                  style: const TextStyle(
                                                    fontWeight: FontWeight.w700,
                                                    color: Colors.white,
                                                  ),
                                                ),
                                        ),
                                      ),
                                      const SizedBox(width: 12),
                                      Expanded(
                                        child: Column(
                                          crossAxisAlignment:
                                              CrossAxisAlignment.start,
                                          children: [
                                            Text(
                                              chapter.title,
                                              maxLines: 1,
                                              overflow: TextOverflow.ellipsis,
                                              style: const TextStyle(
                                                fontWeight: FontWeight.w600,
                                                fontSize: 14.5,
                                              ),
                                            ),
                                            const SizedBox(height: 2),
                                            Text(
                                              formatDuration(Duration(
                                                  seconds:
                                                      chapter.durationSeconds)),
                                              style: const TextStyle(
                                                color: AppTheme.textMuted,
                                                fontSize: 12,
                                              ),
                                            ),
                                          ],
                                        ),
                                      ),
                                      const SizedBox(width: 8),
                                      if (chapter.vipOnly)
                                        LiquidVipBadge(
                                          label: 'VIP',
                                          locked: chapter.locked,
                                        )
                                      else
                                        LiquidGlassPlayButton(
                                          size: 34,
                                          filledAccent: true,
                                          onTap: () => _playChapter(chapter),
                                        ),
                                    ],
                                  ),
                                ),
                              ),
                              if (_series != null &&
                                  _series!.books
                                      .where((b) => b.id != book.id)
                                      .isNotEmpty) ...[
                                const SizedBox(height: 22),
                                Text(
                                  'More in ${_series!.title}',
                                  style: const TextStyle(
                                    fontSize: 18,
                                    fontWeight: FontWeight.w700,
                                  ),
                                ),
                                const SizedBox(height: 10),
                                ..._series!.books
                                    .where((b) => b.id != book.id)
                                    .map(
                                      (sibling) => LiquidGlassCard(
                                        margin:
                                            const EdgeInsets.only(bottom: 10),
                                        borderRadius: 18,
                                        padding: const EdgeInsets.all(10),
                                        onTap: () => Navigator.of(context).push(
                                          MaterialPageRoute(
                                            builder: (_) => BookDetailScreen(
                                                bookId: sibling.id),
                                          ),
                                        ),
                                        child: Row(
                                          children: [
                                            Container(
                                              width: 42,
                                              height: 42,
                                              decoration: BoxDecoration(
                                                shape: BoxShape.circle,
                                                color: Colors.white
                                                    .withValues(alpha: 0.20),
                                                border: Border.all(
                                                  color: Colors.white
                                                      .withValues(alpha: 0.45),
                                                ),
                                              ),
                                              child: Center(
                                                child: Text(
                                                  sibling.seriesOrder != null
                                                      ? '#${sibling.seriesOrder}'
                                                      : '•',
                                                  style: const TextStyle(
                                                    fontWeight: FontWeight.w700,
                                                  ),
                                                ),
                                              ),
                                            ),
                                            const SizedBox(width: 12),
                                            Expanded(
                                              child: Column(
                                                crossAxisAlignment:
                                                    CrossAxisAlignment.start,
                                                children: [
                                                  Text(
                                                    sibling.title,
                                                    maxLines: 1,
                                                    overflow:
                                                        TextOverflow.ellipsis,
                                                    style: const TextStyle(
                                                      fontWeight:
                                                          FontWeight.w700,
                                                    ),
                                                  ),
                                                  Text(
                                                    sibling.author,
                                                    style: const TextStyle(
                                                      color: AppTheme
                                                          .textSecondary,
                                                      fontSize: 12.5,
                                                    ),
                                                  ),
                                                ],
                                              ),
                                            ),
                                            const Icon(
                                              Icons.chevron_right_rounded,
                                              color: AppTheme.textSecondary,
                                            ),
                                          ],
                                        ),
                                      ),
                                    ),
                              ],
                            ],
                          ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _MetaChip extends StatelessWidget {
  final String label;
  final IconData? icon;

  const _MetaChip({required this.label, this.icon});

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
      decoration: BoxDecoration(
        color: Colors.white.withValues(alpha: 0.18),
        borderRadius: BorderRadius.circular(999),
        border: Border.all(color: Colors.white.withValues(alpha: 0.36)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (icon != null) ...[
            Icon(icon, size: 13, color: Colors.white),
            const SizedBox(width: 4),
          ],
          Flexible(
            child: Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                fontSize: 11,
                fontWeight: FontWeight.w600,
                color: Colors.white,
              ),
            ),
          ),
        ],
      ),
    );
  }
}
