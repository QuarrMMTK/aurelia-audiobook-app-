import 'dart:ui';
import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../core/api_client.dart';
import '../../core/auth_state.dart';
import '../../core/constants.dart';
import '../../core/glass_widgets.dart';
import '../../core/models.dart';
import '../../core/theme.dart';
import '../../services/audio_player_handler.dart';
import '../book_detail/book_detail_screen.dart';
import '../explore/explore_screen.dart';
import '../library/library_screen.dart';
import '../player/player_screen.dart';
import '../settings/user_settings_screen.dart';
import '../vip/vip_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _tabIndex = 0;
  int _filterSeq = 0;
  final ValueNotifier<ExploreFilterRequest> _exploreFilter =
      ValueNotifier<ExploreFilterRequest>(const ExploreFilterRequest());

  static const List<GlassDockItem> _dockItems = [
    GlassDockItem(
      icon: Icons.home_outlined,
      activeIcon: Icons.home_rounded,
      label: 'Home',
    ),
    GlassDockItem(
      icon: Icons.search_rounded,
      activeIcon: Icons.search_rounded,
      label: 'Explore',
    ),
    GlassDockItem(
      icon: Icons.library_books_outlined,
      activeIcon: Icons.library_books_rounded,
      label: 'Library',
    ),
    GlassDockItem(
      icon: Icons.workspace_premium_outlined,
      activeIcon: Icons.workspace_premium_rounded,
      label: 'VIP',
    ),
  ];

  @override
  void dispose() {
    _exploreFilter.dispose();
    super.dispose();
  }

  void _jumpToExplore({
    String? query,
    String? category,
    String? releaseStatus,
    bool vipOnly = false,
  }) {
    _filterSeq += 1;
    _exploreFilter.value = ExploreFilterRequest(
      query: query,
      category: category,
      releaseStatus: releaseStatus,
      vipOnly: vipOnly,
      version: _filterSeq,
    );
    setState(() => _tabIndex = 1);
  }

  @override
  Widget build(BuildContext context) {
    final handler = context.watch<AudiobookPlayerHandler>();
    final variant = switch (_tabIndex) {
      2 => LiquidBackdropVariant.library,
      _ => LiquidBackdropVariant.home,
    };

    return Scaffold(
      extendBody: true,
      backgroundColor: AppTheme.bgDeep,
      body: LiquidGlassBackground(
        variant: variant,
        child: Stack(
          children: [
            IndexedStack(
              index: _tabIndex,
              children: [
                _DiscoverTab(
                  onOpenExplore: ({
                    query,
                    category,
                    releaseStatus,
                    vipOnly = false,
                  }) =>
                      _jumpToExplore(
                    query: query,
                    category: category,
                    releaseStatus: releaseStatus,
                    vipOnly: vipOnly,
                  ),
                  onOpenLibrary: () => setState(() => _tabIndex = 2),
                  onOpenVip: () => setState(() => _tabIndex = 3),
                ),
                ExploreScreen(filterNotifier: _exploreFilter),
                LibraryScreen(
                  onOpenExplore: () => _jumpToExplore(),
                  onOpenVip: () => setState(() => _tabIndex = 3),
                ),
                const VipScreen(),
              ],
            ),
            // Floating frosted mini-player & 4-tab bottom dock
            Positioned(
              left: 0,
              right: 0,
              bottom: 0,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  ValueListenableBuilder<String?>(
                    valueListenable: handler.activeChapterId,
                    builder: (context, chapterId, _) {
                      if (chapterId == null) return const SizedBox.shrink();
                      return _MiniPlayerBar(handler: handler);
                    },
                  ),
                  LiquidGlassBottomDock(
                    selectedIndex: _tabIndex,
                    onSelected: (idx) => setState(() => _tabIndex = idx),
                    items: _dockItems,
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _CategoryMeta {
  final String label;
  final String? filterCategory;
  final bool vipOnly;
  final IconData icon;
  final Color glow;

  const _CategoryMeta({
    required this.label,
    required this.icon,
    required this.glow,
    this.filterCategory,
    this.vipOnly = false,
  });
}

class _DiscoverTab extends StatefulWidget {
  final void Function({
    String? query,
    String? category,
    String? releaseStatus,
    bool vipOnly,
  }) onOpenExplore;
  final VoidCallback onOpenLibrary;
  final VoidCallback onOpenVip;

  const _DiscoverTab({
    required this.onOpenExplore,
    required this.onOpenLibrary,
    required this.onOpenVip,
  });

  @override
  State<_DiscoverTab> createState() => _DiscoverTabState();
}

class _DiscoverTabState extends State<_DiscoverTab> {
  final TextEditingController _searchCtrl = TextEditingController();
  final PageController _heroCtrl = PageController(viewportFraction: 1.0);
  int _heroPage = 0;

  List<PlaybackProgressItem> _continueListening = [];
  List<AudiobookSummary> _newReleases = [];
  List<AudiobookSummary> _vipPicks = [];
  bool _loading = true;
  String? _error;

  static const List<_CategoryMeta> _baseCategories = [
    _CategoryMeta(
      label: 'Mystery',
      filterCategory: 'Mystery',
      icon: Icons.auto_awesome_rounded,
      glow: Color(0xFF9B6BFF),
    ),
    _CategoryMeta(
      label: 'Science',
      filterCategory: 'Science',
      icon: Icons.science_rounded,
      glow: Color(0xFF3FA6FF),
    ),
    _CategoryMeta(
      label: 'Tech',
      filterCategory: 'Technology',
      icon: Icons.memory_rounded,
      glow: Color(0xFFFF68B8),
    ),
    _CategoryMeta(
      label: 'History',
      filterCategory: 'History',
      icon: Icons.history_edu_rounded,
      glow: Color(0xFF7B61FF),
    ),
    _CategoryMeta(
      label: 'VIP',
      vipOnly: true,
      icon: Icons.workspace_premium_rounded,
      glow: Color(0xFFF59E0B),
    ),
  ];

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    _heroCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    final api = context.read<ApiClient>();
    try {
      final results = await Future.wait([
        api.getContinueListening(),
        api.getNewReleases(),
        api.getVipPicks(),
      ]);
      if (!mounted) return;
      setState(() {
        _continueListening = results[0] as List<PlaybackProgressItem>;
        _newReleases = results[1] as List<AudiobookSummary>;
        _vipPicks = results[2] as List<AudiobookSummary>;
        _heroPage = 0;
      });
    } catch (err) {
      if (!mounted) return;
      setState(() => _error = api.extractError(err));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  List<AudiobookSummary> get _featuredBooks {
    final seen = <String>{};
    final out = <AudiobookSummary>[];
    for (final book in [..._vipPicks, ..._newReleases]) {
      if (seen.add(book.id)) out.add(book);
      if (out.length >= 5) break;
    }
    return out;
  }

  List<AudiobookSummary> get _releasingBooks {
    final seen = <String>{};
    return [..._newReleases, ..._vipPicks]
        .where((b) =>
            b.releaseStatus.toUpperCase() == 'ONGOING' && seen.add(b.id))
        .toList();
  }

  String _greeting() {
    final hour = DateTime.now().hour;
    if (hour < 12) return 'Good Morning';
    if (hour < 18) return 'Good Afternoon';
    return 'Good Evening';
  }

  void _openBook(String bookId) {
    Navigator.of(context)
        .push(MaterialPageRoute(builder: (_) => BookDetailScreen(bookId: bookId)))
        .then((_) => _load());
  }

  void _openSettings() {
    Navigator.of(context).push(
      MaterialPageRoute(builder: (_) => const UserSettingsScreen()),
    );
  }

  void _showAccountSheet(UserProfile? user) {
    showModalBottomSheet<void>(
      context: context,
      builder: (ctx) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 20, 20, 16),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (user != null) ...[
                Row(
                  children: [
                    UserAvatarCircle(
                      user: user,
                      size: 50,
                      showVipStar: user.vipActive,
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              Flexible(
                                child: Text(
                                  user.displayName,
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                  style: const TextStyle(
                                    fontWeight: FontWeight.w700,
                                    fontSize: 16,
                                  ),
                                ),
                              ),
                              if (user.vipActive) ...[
                                const SizedBox(width: 6),
                                const LiquidVipStarMark(size: 18),
                              ],
                            ],
                          ),
                          Text(
                            user.email,
                            style: const TextStyle(
                              color: AppTheme.textMuted,
                              fontSize: 12.5,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 16),
                const Divider(),
              ],
              ListTile(
                contentPadding: EdgeInsets.zero,
                leading: const Icon(Icons.settings_rounded,
                    color: Colors.white),
                title: const Text('User Settings'),
                subtitle: const Text(
                  'Name, profile picture & password',
                  style: TextStyle(color: AppTheme.textMuted, fontSize: 12),
                ),
                onTap: () {
                  Navigator.of(ctx).pop();
                  _openSettings();
                },
              ),
              ListTile(
                contentPadding: EdgeInsets.zero,
                leading: const Icon(Icons.workspace_premium_rounded,
                    color: AppTheme.vipGold),
                title: const Text('VIP Membership'),
                onTap: () {
                  Navigator.of(ctx).pop();
                  widget.onOpenVip();
                },
              ),
              ListTile(
                contentPadding: EdgeInsets.zero,
                leading: const Icon(Icons.logout_rounded,
                    color: Color(0xFFFF9AB3)),
                title: const Text('Sign out'),
                onTap: () {
                  Navigator.of(ctx).pop();
                  context.read<AuthState>().logout();
                },
              ),
            ],
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final user = context.watch<AuthState>().user;
    final bottomInset = MediaQuery.of(context).padding.bottom + 116;
    final featured = _featuredBooks;
    final firstName = (user?.displayName.trim().isNotEmpty ?? false)
        ? user!.displayName.trim().split(' ').first
        : 'Listener';

    return SafeArea(
      bottom: false,
      child: _loading
          ? const Center(child: CircularProgressIndicator())
          : _error != null
              ? Center(
                  child: Padding(
                    padding: const EdgeInsets.all(24),
                    child: LiquidGlassCard(
                      padding: const EdgeInsets.all(22),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Text(
                            _error!,
                            textAlign: TextAlign.center,
                            style: const TextStyle(color: Colors.white),
                          ),
                          const SizedBox(height: 14),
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
                  child: ListView(
                    padding: EdgeInsets.fromLTRB(20, 12, 20, bottomInset),
                    children: [
                      // Top Bar mirroring the reference left screen with Aurelia brand mark
                      Row(
                        children: [
                          LiquidGlassIconButton(
                            icon: Icons.menu_rounded,
                            tooltip: 'Account menu',
                            onPressed: () => _showAccountSheet(user),
                          ),
                          const SizedBox(width: 10),
                          const AureliaLogoMark(size: 36, borderRadius: 11),
                          const SizedBox(width: 8),
                          const Text(
                            'Aurelia',
                            style: TextStyle(
                              fontSize: 18,
                              fontWeight: FontWeight.w800,
                              letterSpacing: -0.3,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                          const Spacer(),
                          LiquidGlassIconButton(
                            icon: Icons.workspace_premium_rounded,
                            tooltip: 'VIP Plans',
                            iconColor: user?.vipActive == true
                                ? const Color(0xFFFDE68A)
                                : Colors.white,
                            showBadge: user?.vipActive != true,
                            onPressed: widget.onOpenVip,
                          ),
                          const SizedBox(width: 10),
                          UserAvatarCircle(
                            user: user,
                            size: 42,
                            showVipStar: user?.vipActive ?? false,
                            onTap: () => _showAccountSheet(user),
                          ),
                        ],
                      ),
                      const SizedBox(height: 16),
                      // Greeting block
                      Text(
                        _greeting(),
                        style: const TextStyle(
                          fontSize: 15,
                          color: AppTheme.textSecondary,
                          fontWeight: FontWeight.w400,
                        ),
                      ),
                      const SizedBox(height: 2),
                      Row(
                        children: [
                          Flexible(
                            child: Text(
                              '$firstName 👋',
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 28,
                                fontWeight: FontWeight.w800,
                                letterSpacing: -0.5,
                                color: AppTheme.textPrimary,
                              ),
                            ),
                          ),
                          if (user?.vipActive == true) ...[
                            const SizedBox(width: 8),
                            const LiquidVipStarMark(size: 24),
                          ],
                        ],
                      ),
                      const SizedBox(height: 16),
                      // Search pill + filter button row
                      Row(
                        children: [
                          Expanded(
                            child: LiquidGlassCard(
                              borderRadius: 999,
                              padding:
                                  const EdgeInsets.symmetric(horizontal: 14),
                              child: Row(
                                children: [
                                  const Icon(
                                    Icons.search_rounded,
                                    color: AppTheme.textSecondary,
                                    size: 20,
                                  ),
                                  const SizedBox(width: 8),
                                  Expanded(
                                    child: TextField(
                                      controller: _searchCtrl,
                                      textInputAction: TextInputAction.search,
                                      onSubmitted: (val) =>
                                          widget.onOpenExplore(
                                        query: val.trim(),
                                      ),
                                      style: const TextStyle(
                                        color: AppTheme.textPrimary,
                                        fontSize: 14,
                                      ),
                                      decoration: const InputDecoration(
                                        hintText:
                                            'Search audiobooks, authors...',
                                        hintStyle: TextStyle(
                                            color: AppTheme.textMuted),
                                        border: InputBorder.none,
                                        enabledBorder: InputBorder.none,
                                        focusedBorder: InputBorder.none,
                                        filled: false,
                                        contentPadding:
                                            EdgeInsets.symmetric(vertical: 13),
                                      ),
                                    ),
                                  ),
                                ],
                              ),
                            ),
                          ),
                          const SizedBox(width: 10),
                          LiquidGlassIconButton(
                            icon: Icons.tune_rounded,
                            tooltip: 'Filter catalog',
                            size: 46,
                            borderRadius: 16,
                            onPressed: () => widget.onOpenExplore(
                              query: _searchCtrl.text.trim(),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 20),
                      // Featured "Today's Pick" hero carousel banner
                      if (featured.isNotEmpty) ...[
                        SizedBox(
                          height: 196,
                          child: PageView.builder(
                            controller: _heroCtrl,
                            itemCount: featured.length,
                            onPageChanged: (idx) =>
                                setState(() => _heroPage = idx),
                            itemBuilder: (_, idx) => _HeroPickCard(
                              book: featured[idx],
                              index: idx,
                              pageCount: featured.length,
                              currentPage: _heroPage,
                              onTap: () => _openBook(featured[idx].id),
                            ),
                          ),
                        ),
                        const SizedBox(height: 22),
                      ],
                      // Circular Glowing Categories Row
                      _SectionHeader(
                        title: 'Categories',
                        actionLabel: 'See All',
                        onAction: () => widget.onOpenExplore(),
                      ),
                      const SizedBox(height: 12),
                      SizedBox(
                        height: 86,
                        child: ListView.separated(
                          scrollDirection: Axis.horizontal,
                          itemCount: _baseCategories.length,
                          separatorBuilder: (_, __) =>
                              const SizedBox(width: 10),
                          itemBuilder: (_, idx) {
                            final cat = _baseCategories[idx];
                            return LiquidCategoryCircle(
                              label: cat.label,
                              icon: cat.icon,
                              glowColor: cat.glow,
                              onTap: () => widget.onOpenExplore(
                                category: cat.filterCategory,
                                vipOnly: cat.vipOnly,
                              ),
                            );
                          },
                        ),
                      ),
                      const SizedBox(height: 20),
                      // Continue Listening / Recently Played list rows
                      if (_continueListening.isNotEmpty) ...[
                        _SectionHeader(
                          title: 'Recently Played',
                          actionLabel: 'See All',
                          onAction: widget.onOpenLibrary,
                        ),
                        const SizedBox(height: 10),
                        ..._continueListening.take(3).toList().asMap().entries.map(
                          (entry) {
                            final idx = entry.key;
                            final item = entry.value;
                            return LiquidGlassCard(
                              margin: const EdgeInsets.only(bottom: 10),
                              borderRadius: 20,
                              padding: const EdgeInsets.all(10),
                              onTap: () => _openBook(item.bookId),
                              child: Row(
                                children: [
                                  CoverArtBox(
                                    coverUrl: item.coverUrl,
                                    width: 56,
                                    height: 56,
                                    borderRadius: 14,
                                    seedIndex: idx,
                                  ),
                                  const SizedBox(width: 12),
                                  Expanded(
                                    child: Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Text(
                                          item.bookTitle,
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                          style: const TextStyle(
                                            fontWeight: FontWeight.w700,
                                            fontSize: 15,
                                          ),
                                        ),
                                        const SizedBox(height: 2),
                                        Text(
                                          '${item.bookAuthor} · Ch ${item.chapterNumber}',
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                          style: const TextStyle(
                                            color: AppTheme.textSecondary,
                                            fontSize: 12.5,
                                          ),
                                        ),
                                        const SizedBox(height: 6),
                                        ClipRRect(
                                          borderRadius:
                                              BorderRadius.circular(99),
                                          child: LinearProgressIndicator(
                                            value: item.ratio,
                                            minHeight: 4,
                                            backgroundColor: Colors.white
                                                .withValues(alpha: 0.22),
                                            valueColor:
                                                const AlwaysStoppedAnimation<
                                                    Color>(AppTheme.accentPink),
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                  const SizedBox(width: 10),
                                  LiquidGlassPlayButton(
                                    size: 38,
                                    onTap: () => _openBook(item.bookId),
                                  ),
                                ],
                              ),
                            );
                          },
                        ),
                        const SizedBox(height: 16),
                      ],
                      // Currently Releasing books section
                      if (_releasingBooks.isNotEmpty) ...[
                        _SectionHeader(
                          title: 'Currently Releasing',
                          actionLabel: 'See All',
                          onAction: () =>
                              widget.onOpenExplore(releaseStatus: 'ONGOING'),
                        ),
                        const SizedBox(height: 10),
                        ..._releasingBooks.take(3).toList().asMap().entries.map(
                          (entry) {
                            final idx = entry.key;
                            final book = entry.value;
                            return LiquidGlassCard(
                              margin: const EdgeInsets.only(bottom: 10),
                              borderRadius: 20,
                              padding: const EdgeInsets.all(10),
                              onTap: () => _openBook(book.id),
                              child: Row(
                                children: [
                                  CoverArtBox(
                                    coverUrl: book.coverUrl,
                                    width: 56,
                                    height: 56,
                                    borderRadius: 14,
                                    seedIndex: idx + 1,
                                    showVipBadge: book.vipOnly,
                                  ),
                                  const SizedBox(width: 12),
                                  Expanded(
                                    child: Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Text(
                                          book.title,
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                          style: const TextStyle(
                                            fontWeight: FontWeight.w700,
                                            fontSize: 15,
                                          ),
                                        ),
                                        const SizedBox(height: 3),
                                        Wrap(
                                          spacing: 6,
                                          runSpacing: 4,
                                          crossAxisAlignment:
                                              WrapCrossAlignment.center,
                                          children: [
                                            LiquidReleaseStatusBadge(
                                              releaseStatus: book.releaseStatus,
                                              compact: true,
                                            ),
                                            LiquidEpisodeCountBadge(
                                              count: book.chapterCount,
                                              compact: true,
                                              includeReleased: true,
                                            ),
                                          ],
                                        ),
                                      ],
                                    ),
                                  ),
                                  const SizedBox(width: 10),
                                  LiquidGlassPlayButton(
                                    size: 38,
                                    filledAccent: true,
                                    onTap: () => _openBook(book.id),
                                  ),
                                ],
                              ),
                            );
                          },
                        ),
                        const SizedBox(height: 16),
                      ],
                      // New Releases horizontal carousel
                      _SectionHeader(
                        title: 'New Releases',
                        actionLabel: 'See All',
                        onAction: () => widget.onOpenExplore(),
                      ),
                      const SizedBox(height: 12),
                      if (_newReleases.isEmpty)
                        const LiquidGlassCard(
                          padding: EdgeInsets.all(18),
                          child: Text(
                            'No new releases yet.',
                            style: TextStyle(color: AppTheme.textMuted),
                          ),
                        )
                      else
                        SizedBox(
                          height: 256,
                          child: ListView.separated(
                            scrollDirection: Axis.horizontal,
                            itemCount: _newReleases.length,
                            separatorBuilder: (_, __) =>
                                const SizedBox(width: 12),
                            itemBuilder: (_, idx) => _GlassBookCard(
                              book: _newReleases[idx],
                              index: idx,
                              onTap: () => _openBook(_newReleases[idx].id),
                            ),
                          ),
                        ),
                      const SizedBox(height: 24),
                      // VIP Picks carousel
                      _SectionHeader(
                        title: 'VIP Picks',
                        isVip: true,
                        actionLabel: 'See All',
                        onAction: () => widget.onOpenExplore(vipOnly: true),
                      ),
                      const SizedBox(height: 12),
                      if (_vipPicks.isEmpty)
                        const LiquidGlassCard(
                          padding: EdgeInsets.all(18),
                          child: Text(
                            'No VIP picks yet.',
                            style: TextStyle(color: AppTheme.textMuted),
                          ),
                        )
                      else
                        SizedBox(
                          height: 256,
                          child: ListView.separated(
                            scrollDirection: Axis.horizontal,
                            itemCount: _vipPicks.length,
                            separatorBuilder: (_, __) =>
                                const SizedBox(width: 12),
                            itemBuilder: (_, idx) => _GlassBookCard(
                              book: _vipPicks[idx],
                              index: idx + 2,
                              onTap: () => _openBook(_vipPicks[idx].id),
                            ),
                          ),
                        ),
                    ],
                  ),
                ),
    );
  }
}

class _HeroPickCard extends StatelessWidget {
  final AudiobookSummary book;
  final int index;
  final int pageCount;
  final int currentPage;
  final VoidCallback onTap;

  const _HeroPickCard({
    required this.book,
    required this.index,
    required this.pageCount,
    required this.currentPage,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final resolved = AppConstants.resolveMediaUrl(book.coverUrl);

    return GestureDetector(
      onTap: onTap,
      child: Container(
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(24),
          border: Border.all(
            color: Colors.white.withValues(alpha: 0.48),
            width: 1,
          ),
          boxShadow: const [
            BoxShadow(
              color: Color(0x38201668),
              blurRadius: 24,
              offset: Offset(0, 10),
            ),
          ],
        ),
        child: ClipRRect(
          borderRadius: BorderRadius.circular(23),
          child: Stack(
            fit: StackFit.expand,
            children: [
              // Base ambient sunset-violet portal artwork layer
              DecoratedBox(
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.topLeft,
                    end: Alignment.bottomRight,
                    colors: index.isEven
                        ? const [
                            Color(0xFF4D4AC0),
                            Color(0xFF9F5CE6),
                            Color(0xFFE064A6),
                          ]
                        : const [
                            Color(0xFF3A52C8),
                            Color(0xFF7D55E8),
                            Color(0xFF4DA6FF),
                          ],
                  ),
                ),
              ),
              if (resolved != null && resolved.isNotEmpty)
                Opacity(
                  opacity: 0.55,
                  child: Image.network(
                    resolved,
                    fit: BoxFit.cover,
                    errorBuilder: (_, __, ___) => const SizedBox.shrink(),
                  ),
                ),
              // Soft glowing ring accent mirroring the "Dreamy Escape" hero card
              Positioned(
                right: -20,
                top: -20,
                child: Container(
                  width: 170,
                  height: 170,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    border: Border.all(
                      color: Colors.white.withValues(alpha: 0.50),
                      width: 2.2,
                    ),
                    boxShadow: [
                      BoxShadow(
                        color: const Color(0xFFFF88E6).withValues(alpha: 0.48),
                        blurRadius: 28,
                      ),
                    ],
                  ),
                ),
              ),
              // Readability scrim
              const DecoratedBox(
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.centerLeft,
                    end: Alignment.centerRight,
                    colors: [
                      Color(0xB8211B5C),
                      Color(0x66312572),
                      Color(0x1A000000),
                    ],
                  ),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(18, 16, 18, 14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 10,
                            vertical: 4,
                          ),
                          decoration: BoxDecoration(
                            color: Colors.white.withValues(alpha: 0.22),
                            borderRadius: BorderRadius.circular(999),
                            border: Border.all(
                              color: Colors.white.withValues(alpha: 0.40),
                            ),
                          ),
                          child: const Text(
                            "Today's Pick",
                            style: TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w700,
                              color: Colors.white,
                            ),
                          ),
                        ),
                        if (book.vipOnly) ...[
                          const SizedBox(width: 8),
                          const LiquidVipBadge(),
                        ],
                        const SizedBox(width: 8),
                        LiquidReleaseStatusBadge(
                          releaseStatus: book.releaseStatus,
                          compact: true,
                        ),
                      ],
                    ),
                    const SizedBox(height: 10),
                    SizedBox(
                      width: 210,
                      child: Text(
                        book.title,
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(
                          fontSize: 22,
                          height: 1.15,
                          fontWeight: FontWeight.w800,
                          color: Colors.white,
                          letterSpacing: -0.4,
                        ),
                      ),
                    ),
                    const SizedBox(height: 6),
                    Wrap(
                      spacing: 6,
                      runSpacing: 4,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        LiquidEpisodeCountBadge(
                          count: book.chapterCount,
                          compact: true,
                          includeReleased: true,
                        ),
                        Text(
                          book.category,
                          style: const TextStyle(
                            fontSize: 12,
                            color: AppTheme.textSecondary,
                            fontWeight: FontWeight.w500,
                          ),
                        ),
                      ],
                    ),
                    const Spacer(),
                    Row(
                      children: [
                        LiquidGlassPlayButton(size: 42, onTap: onTap),
                        const Spacer(),
                        if (pageCount > 1)
                          Row(
                            children: List.generate(pageCount, (dot) {
                              final active = dot == currentPage;
                              return AnimatedContainer(
                                duration: const Duration(milliseconds: 200),
                                margin: const EdgeInsets.only(left: 5),
                                width: active ? 16 : 6,
                                height: 6,
                                decoration: BoxDecoration(
                                  borderRadius: BorderRadius.circular(99),
                                  color: active
                                      ? Colors.white
                                      : Colors.white.withValues(alpha: 0.42),
                                ),
                              );
                            }),
                          ),
                      ],
                    ),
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

class _SectionHeader extends StatelessWidget {
  final String title;
  final bool isVip;
  final String? actionLabel;
  final VoidCallback? onAction;

  const _SectionHeader({
    required this.title,
    this.isVip = false,
    this.actionLabel,
    this.onAction,
  });

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        Text(
          title,
          style: const TextStyle(
            fontSize: 18,
            fontWeight: FontWeight.w700,
            letterSpacing: -0.2,
            color: AppTheme.textPrimary,
          ),
        ),
        if (isVip) ...[
          const SizedBox(width: 8),
          const LiquidVipBadge(),
        ],
        const Spacer(),
        if (actionLabel != null && onAction != null)
          GestureDetector(
            onTap: onAction,
            child: Text(
              actionLabel!,
              style: const TextStyle(
                color: AppTheme.textSecondary,
                fontSize: 13,
                fontWeight: FontWeight.w600,
              ),
            ),
          ),
      ],
    );
  }
}

class _GlassBookCard extends StatelessWidget {
  final AudiobookSummary book;
  final int index;
  final VoidCallback onTap;

  const _GlassBookCard({
    required this.book,
    required this.index,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 146,
      child: LiquidGlassCard(
        borderRadius: 20,
        padding: const EdgeInsets.all(8),
        onTap: onTap,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              child: CoverArtBox(
                coverUrl: book.coverUrl,
                width: double.infinity,
                height: double.infinity,
                borderRadius: 14,
                seedIndex: index,
                showVipBadge: book.vipOnly,
              ),
            ),
            const SizedBox(height: 8),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 2),
              child: Text(
                book.title,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  fontWeight: FontWeight.w700,
                  fontSize: 13.5,
                  color: AppTheme.textPrimary,
                ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(2, 1, 2, 4),
              child: Text(
                book.author,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  color: AppTheme.textSecondary,
                  fontSize: 11.5,
                ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(2, 0, 2, 2),
              child: Wrap(
                spacing: 4,
                runSpacing: 4,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  LiquidReleaseStatusBadge(
                    releaseStatus: book.releaseStatus,
                    compact: true,
                  ),
                  LiquidEpisodeCountBadge(
                    count: book.chapterCount,
                    compact: true,
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _MiniPlayerBar extends StatelessWidget {
  final AudiobookPlayerHandler handler;

  const _MiniPlayerBar({required this.handler});

  @override
  Widget build(BuildContext context) {
    return StreamBuilder(
      stream: handler.mediaItem,
      builder: (context, snapshot) {
        final item = snapshot.data;
        if (item == null) return const SizedBox.shrink();
        return Padding(
          padding: const EdgeInsets.fromLTRB(12, 0, 12, 4),
          child: ClipRRect(
            borderRadius: BorderRadius.circular(22),
            child: BackdropFilter(
              filter: ImageFilter.blur(sigmaX: 22, sigmaY: 22),
              child: Material(
                color: Colors.transparent,
                child: InkWell(
                  onTap: () => Navigator.of(context).push(
                    MaterialPageRoute(builder: (_) => const PlayerScreen()),
                  ),
                  child: Container(
                    padding: const EdgeInsets.fromLTRB(10, 8, 10, 8),
                    decoration: BoxDecoration(
                      borderRadius: BorderRadius.circular(22),
                      gradient: LinearGradient(
                        begin: Alignment.topLeft,
                        end: Alignment.bottomRight,
                        colors: [
                          Colors.white.withValues(alpha: 0.30),
                          const Color(0xFF8C70F6).withValues(alpha: 0.30),
                        ],
                      ),
                      border: Border.all(
                        color: Colors.white.withValues(alpha: 0.48),
                      ),
                    ),
                    child: Row(
                      children: [
                        CoverArtBox(
                          coverUrl: item.artUri?.toString(),
                          width: 40,
                          height: 40,
                          borderRadius: 12,
                          fallbackIcon: Icons.graphic_eq_rounded,
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Text(
                                item.title,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontWeight: FontWeight.w700,
                                  fontSize: 13.5,
                                  color: Colors.white,
                                ),
                              ),
                              Text(
                                item.album ?? item.artist ?? '',
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 11.5,
                                  color: AppTheme.textSecondary,
                                ),
                              ),
                            ],
                          ),
                        ),
                        StreamBuilder<bool>(
                          stream: handler.playingStream,
                          builder: (_, playingSnap) {
                            final isPlaying = playingSnap.data ?? false;
                            return LiquidGlassPlayButton(
                              size: 36,
                              isPlaying: isPlaying,
                              filledAccent: true,
                              onTap: () => isPlaying
                                  ? handler.pause()
                                  : handler.play(),
                            );
                          },
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}
