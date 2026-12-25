import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../core/api_client.dart';
import '../../core/auth_state.dart';
import '../../core/constants.dart';
import '../../core/glass_widgets.dart';
import '../../core/models.dart';
import '../../core/theme.dart';
import '../book_detail/book_detail_screen.dart';
import '../settings/user_settings_screen.dart';

class LibraryScreen extends StatefulWidget {
  final VoidCallback? onOpenExplore;
  final VoidCallback? onOpenVip;

  const LibraryScreen({
    super.key,
    this.onOpenExplore,
    this.onOpenVip,
  });

  @override
  State<LibraryScreen> createState() => _LibraryScreenState();
}

class _LibraryScreenState extends State<LibraryScreen> {
  static const List<String> _tabs = ['Favorites', 'History', 'Series', 'VIP'];

  int _selectedTab = 0;
  List<AudiobookSummary> _favorites = [];
  List<PlaybackProgressItem> _history = [];
  List<BookSeriesSummary> _series = [];
  List<AudiobookSummary> _vipPicks = [];
  List<VipPackageModel> _packages = [];
  bool _loading = true;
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
      final results = await Future.wait([
        api.getFavorites(),
        api.getListeningHistory(),
        api.getSeriesList(),
        api.getVipPicks(),
        api.getVipPackages(),
      ]);
      if (!mounted) return;
      setState(() {
        _favorites = results[0] as List<AudiobookSummary>;
        _history = results[1] as List<PlaybackProgressItem>;
        _series = results[2] as List<BookSeriesSummary>;
        _vipPicks = results[3] as List<AudiobookSummary>;
        _packages = results[4] as List<VipPackageModel>;
      });
    } catch (err) {
      if (!mounted) return;
      setState(() => _error = api.extractError(err));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _openBook(String bookId) {
    Navigator.of(context)
        .push(MaterialPageRoute(builder: (_) => BookDetailScreen(bookId: bookId)))
        .then((_) => _load());
  }

  Future<void> _removeFavorite(AudiobookSummary book) async {
    final api = context.read<ApiClient>();
    try {
      await api.removeFavorite(book.id);
      if (!mounted) return;
      setState(() => _favorites.removeWhere((b) => b.id == book.id));
    } catch (err) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(api.extractError(err))),
      );
    }
  }

  void _showFavoriteActions(AudiobookSummary book) {
    showModalBottomSheet<void>(
      context: context,
      builder: (ctx) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(
              title: Text(
                book.title,
                style: const TextStyle(fontWeight: FontWeight.w700),
              ),
              subtitle: Text(book.author),
            ),
            ListTile(
              leading: const Icon(Icons.play_circle_outline_rounded),
              title: const Text('Open audiobook'),
              onTap: () {
                Navigator.of(ctx).pop();
                _openBook(book.id);
              },
            ),
            ListTile(
              leading: const Icon(Icons.favorite_border_rounded,
                  color: Color(0xFFFF9AB3)),
              title: const Text('Remove from Favorites'),
              onTap: () {
                Navigator.of(ctx).pop();
                _removeFavorite(book);
              },
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _openSeriesSheet(BookSeriesSummary summary) async {
    final api = context.read<ApiClient>();
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      builder: (ctx) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 18, 20, 20),
          child: FutureBuilder<BookSeriesDetail>(
            future: api.getSeriesDetail(summary.id),
            builder: (ctx, snap) {
              if (snap.connectionState == ConnectionState.waiting) {
                return const SizedBox(
                  height: 180,
                  child: Center(child: CircularProgressIndicator()),
                );
              }
              if (snap.hasError || !snap.hasData) {
                return SizedBox(
                  height: 140,
                  child: Center(
                    child: Text(
                      snap.hasError
                          ? api.extractError(snap.error!)
                          : 'Could not load series.',
                      textAlign: TextAlign.center,
                    ),
                  ),
                );
              }
              final detail = snap.data!;
              return Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    detail.title,
                    style: const TextStyle(
                      fontSize: 20,
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                  if (detail.description != null &&
                      detail.description!.isNotEmpty) ...[
                    const SizedBox(height: 6),
                    Text(
                      detail.description!,
                      style: const TextStyle(
                        color: AppTheme.textSecondary,
                        fontSize: 13,
                      ),
                    ),
                  ],
                  const SizedBox(height: 14),
                  if (detail.books.isEmpty)
                    const Text(
                      'No published books in this series yet.',
                      style: TextStyle(color: AppTheme.textMuted),
                    )
                  else
                    ConstrainedBox(
                      constraints: const BoxConstraints(maxHeight: 320),
                      child: ListView.builder(
                        shrinkWrap: true,
                        itemCount: detail.books.length,
                        itemBuilder: (_, idx) {
                          final b = detail.books[idx];
                          return ListTile(
                            contentPadding: EdgeInsets.zero,
                            leading: CoverArtBox(
                              coverUrl: b.coverUrl,
                              width: 46,
                              height: 46,
                              borderRadius: 12,
                              seedIndex: idx,
                            ),
                            title: Text(
                              b.seriesOrder != null
                                  ? 'Book ${b.seriesOrder}: ${b.title}'
                                  : b.title,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(fontWeight: FontWeight.w600),
                            ),
                            subtitle: Text(
                              b.author,
                              style: const TextStyle(color: AppTheme.textMuted),
                            ),
                            trailing: LiquidGlassPlayButton(
                              size: 34,
                              filledAccent: true,
                              onTap: () {
                                Navigator.of(ctx).pop();
                                _openBook(b.id);
                              },
                            ),
                            onTap: () {
                              Navigator.of(ctx).pop();
                              _openBook(b.id);
                            },
                          );
                        },
                      ),
                    ),
                ],
              );
            },
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final user = context.watch<AuthState>().user;
    final bottomInset = MediaQuery.of(context).padding.bottom + 112;

    return SafeArea(
      bottom: false,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // Header mirroring the reference right screen ("My Library" + twin circular glass icons)
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 14, 20, 14),
            child: Row(
              children: [
                const Expanded(
                  child: Text(
                    'My Library',
                    style: TextStyle(
                      fontSize: 28,
                      fontWeight: FontWeight.w800,
                      letterSpacing: -0.5,
                      color: AppTheme.textPrimary,
                    ),
                  ),
                ),
                LiquidGlassIconButton(
                  icon: Icons.search_rounded,
                  tooltip: 'Search catalog',
                  onPressed: widget.onOpenExplore,
                ),
                const SizedBox(width: 10),
                LiquidGlassIconButton(
                  icon: Icons.settings_rounded,
                  tooltip: 'User settings',
                  onPressed: () => Navigator.of(context).push(
                    MaterialPageRoute(
                        builder: (_) => const UserSettingsScreen()),
                  ),
                ),
              ],
            ),
          ),
          // Segmented frosted pill tabs (solid violet active pill)
          SizedBox(
            height: 40,
            child: ListView.separated(
              padding: const EdgeInsets.symmetric(horizontal: 20),
              scrollDirection: Axis.horizontal,
              itemCount: _tabs.length,
              separatorBuilder: (_, __) => const SizedBox(width: 8),
              itemBuilder: (_, idx) => LiquidGlassPill(
                label: _tabs[idx],
                selected: _selectedTab == idx,
                padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 8),
                onTap: () => setState(() => _selectedTab = idx),
              ),
            ),
          ),
          const SizedBox(height: 16),
          // Action / Membership card mirroring "Create New Playlist" glass card
          if (user != null)
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 20),
              child: LiquidGlassCard(
                borderRadius: 22,
                padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 14),
                borderColor: user.vipActive
                    ? AppTheme.vipGold.withValues(alpha: 0.65)
                    : AppTheme.glassBorder,
                onTap: widget.onOpenVip,
                child: Row(
                  children: [
                    Container(
                      width: 48,
                      height: 48,
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(14),
                        gradient: user.vipActive
                            ? const LinearGradient(
                                colors: [Color(0xFFFDE68A), Color(0xFFF59E0B)],
                              )
                            : LinearGradient(
                                colors: [
                                  Colors.white.withValues(alpha: 0.34),
                                  Colors.white.withValues(alpha: 0.16),
                                ],
                              ),
                        border: Border.all(
                          color: Colors.white.withValues(alpha: 0.50),
                        ),
                      ),
                      child: Icon(
                        user.vipActive
                            ? Icons.workspace_premium_rounded
                            : Icons.add_rounded,
                        size: 26,
                        color: user.vipActive
                            ? const Color(0xFF2C1903)
                            : Colors.white,
                      ),
                    ),
                    const SizedBox(width: 14),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              Flexible(
                                child: Text(
                                  user.vipActive
                                      ? user.displayName
                                      : 'Explore VIP Plans',
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                  style: const TextStyle(
                                    fontWeight: FontWeight.w700,
                                    fontSize: 15.5,
                                    color: AppTheme.textPrimary,
                                  ),
                                ),
                              ),
                              if (user.vipActive) ...[
                                const SizedBox(width: 6),
                                const LiquidVipStarMark(size: 17),
                              ],
                            ],
                          ),
                          const SizedBox(height: 2),
                          Text(
                            user.vipActive
                                ? (user.vipExpiresAt != null
                                    ? 'Active until ${user.vipExpiresAt!.toLocal().toString().split(' ').first}'
                                    : 'Unlimited VIP access unlocked')
                                : (_packages.isNotEmpty
                                    ? 'Plans from \$${(_packages.first.priceCents / 100).toStringAsFixed(2)} / ${_packages.first.durationDays} days'
                                    : 'Unlock exclusive audiobooks & chapters'),
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                              color: AppTheme.textSecondary,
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
          const SizedBox(height: 16),
          Expanded(
            child: _loading
                ? const Center(child: CircularProgressIndicator())
                : _error != null
                    ? Center(
                        child: Padding(
                          padding: const EdgeInsets.all(24),
                          child: LiquidGlassCard(
                            padding: const EdgeInsets.all(20),
                            child: Column(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Text(_error!, textAlign: TextAlign.center),
                                const SizedBox(height: 12),
                                ElevatedButton(
                                  onPressed: _load,
                                  child: const Text('Retry'),
                                ),
                              ],
                            ),
                          ),
                        ),
                      )
                    : RefreshIndicator(
                        onRefresh: _load,
                        child: _buildActiveList(bottomInset),
                      ),
          ),
        ],
      ),
    );
  }

  Widget _buildActiveList(double bottomInset) {
    switch (_selectedTab) {
      case 0:
        if (_favorites.isEmpty) {
          return _emptyState(
            Icons.favorite_border_rounded,
            'No favorites yet',
            'Tap the heart on any audiobook to save it here.',
          );
        }
        return ListView.builder(
          padding: EdgeInsets.fromLTRB(20, 0, 20, bottomInset),
          itemCount: _favorites.length,
          itemBuilder: (_, idx) {
            final book = _favorites[idx];
            return _LibraryRowCard(
              coverUrl: book.coverUrl,
              title: book.title,
              subtitle: book.author,
              releaseStatus: book.releaseStatus,
              episodeCount: book.chapterCount,
              seedIndex: idx,
              showVipBadge: book.vipOnly,
              onTap: () => _openBook(book.id),
              onMore: () => _showFavoriteActions(book),
            );
          },
        );
      case 1:
        if (_history.isEmpty) {
          return _emptyState(
            Icons.history_rounded,
            'No listening history yet',
            'Start listening to resume right where you left off.',
          );
        }
        return ListView.builder(
          padding: EdgeInsets.fromLTRB(20, 0, 20, bottomInset),
          itemCount: _history.length,
          itemBuilder: (_, idx) {
            final h = _history[idx];
            return _LibraryRowCard(
              coverUrl: h.coverUrl,
              title: h.bookTitle,
              subtitle:
                  'Ch ${h.chapterNumber} · ${formatDuration(Duration(seconds: h.positionSeconds))}${h.completed ? ' · Done' : ''}',
              seedIndex: idx + 2,
              progress: h.completed ? 1.0 : h.ratio,
              onTap: () => _openBook(h.bookId),
            );
          },
        );
      case 2:
        if (_series.isEmpty) {
          return _emptyState(
            Icons.collections_bookmark_outlined,
            'No series available',
            'Multi-book collections will appear here once published.',
          );
        }
        return ListView.builder(
          padding: EdgeInsets.fromLTRB(20, 0, 20, bottomInset),
          itemCount: _series.length,
          itemBuilder: (_, idx) {
            final s = _series[idx];
            return _LibraryRowCard(
              coverUrl: s.coverUrl,
              title: s.title,
              subtitle:
                  '${s.publishedBookCount} Books',
              seedIndex: idx + 1,
              fallbackIcon: Icons.collections_bookmark_rounded,
              onTap: () => _openSeriesSheet(s),
            );
          },
        );
      default:
        if (_vipPicks.isEmpty) {
          return _emptyState(
            Icons.workspace_premium_outlined,
            'No VIP titles yet',
            'Exclusive VIP releases will appear here.',
          );
        }
        return ListView.builder(
          padding: EdgeInsets.fromLTRB(20, 0, 20, bottomInset),
          itemCount: _vipPicks.length,
          itemBuilder: (_, idx) {
            final book = _vipPicks[idx];
            return _LibraryRowCard(
              coverUrl: book.coverUrl,
              title: book.title,
              subtitle: book.author,
              releaseStatus: book.releaseStatus,
              episodeCount: book.chapterCount,
              seedIndex: idx + 3,
              showVipBadge: true,
              onTap: () => _openBook(book.id),
            );
          },
        );
    }
  }

  Widget _emptyState(IconData icon, String title, String subtitle) {
    return ListView(
      padding: const EdgeInsets.all(24),
      children: [
        const SizedBox(height: 36),
        LiquidGlassCard(
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 28),
          child: Column(
            children: [
              Icon(icon, size: 42, color: AppTheme.textSecondary),
              const SizedBox(height: 12),
              Text(
                title,
                style: const TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.w700,
                ),
              ),
              const SizedBox(height: 4),
              Text(
                subtitle,
                textAlign: TextAlign.center,
                style: const TextStyle(
                  color: AppTheme.textMuted,
                  fontSize: 13,
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

class _LibraryRowCard extends StatelessWidget {
  final String? coverUrl;
  final String title;
  final String subtitle;
  final int seedIndex;
  final IconData fallbackIcon;
  final bool showVipBadge;
  final String? releaseStatus;
  final int? episodeCount;
  final double? progress;
  final VoidCallback onTap;
  final VoidCallback? onMore;

  const _LibraryRowCard({
    required this.coverUrl,
    required this.title,
    required this.subtitle,
    required this.seedIndex,
    required this.onTap,
    this.fallbackIcon = Icons.menu_book_rounded,
    this.showVipBadge = false,
    this.releaseStatus,
    this.episodeCount,
    this.progress,
    this.onMore,
  });

  @override
  Widget build(BuildContext context) {
    return LiquidGlassCard(
      margin: const EdgeInsets.only(bottom: 12),
      borderRadius: 20,
      padding: const EdgeInsets.fromLTRB(10, 10, 10, 10),
      onTap: onTap,
      child: Row(
        children: [
          CoverArtBox(
            coverUrl: coverUrl,
            width: 56,
            height: 56,
            borderRadius: 14,
            seedIndex: seedIndex,
            fallbackIcon: fallbackIcon,
            showVipBadge: showVipBadge,
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  title,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    fontWeight: FontWeight.w700,
                    fontSize: 15,
                    color: AppTheme.textPrimary,
                  ),
                ),
                const SizedBox(height: 3),
                Text(
                  subtitle,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    color: AppTheme.textSecondary,
                    fontSize: 12.5,
                  ),
                ),
                if (releaseStatus != null || episodeCount != null) ...[
                  const SizedBox(height: 5),
                  Wrap(
                    spacing: 5,
                    runSpacing: 4,
                    crossAxisAlignment: WrapCrossAlignment.center,
                    children: [
                      if (releaseStatus != null)
                        LiquidReleaseStatusBadge(
                          releaseStatus: releaseStatus!,
                          compact: true,
                        ),
                      if (episodeCount != null)
                        LiquidEpisodeCountBadge(
                          count: episodeCount!,
                          compact: true,
                          includeReleased: true,
                        ),
                    ],
                  ),
                ],
                if (progress != null) ...[
                  const SizedBox(height: 7),
                  ClipRRect(
                    borderRadius: BorderRadius.circular(99),
                    child: LinearProgressIndicator(
                      value: progress!.clamp(0.0, 1.0),
                      minHeight: 4,
                      backgroundColor: Colors.white.withValues(alpha: 0.22),
                      valueColor: const AlwaysStoppedAnimation<Color>(
                        AppTheme.accentPink,
                      ),
                    ),
                  ),
                ],
              ],
            ),
          ),
          const SizedBox(width: 10),
          LiquidGlassPlayButton(
            size: 36,
            filledAccent: true,
            onTap: onTap,
          ),
          if (onMore != null) ...[
            const SizedBox(width: 4),
            IconButton(
              icon: const Icon(
                Icons.more_horiz_rounded,
                color: AppTheme.textSecondary,
              ),
              padding: EdgeInsets.zero,
              constraints: const BoxConstraints(minWidth: 32, minHeight: 32),
              onPressed: onMore,
            ),
          ],
        ],
      ),
    );
  }
}
