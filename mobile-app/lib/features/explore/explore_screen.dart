import 'dart:async';
import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../core/api_client.dart';
import '../../core/constants.dart';
import '../../core/glass_widgets.dart';
import '../../core/models.dart';
import '../../core/theme.dart';
import '../book_detail/book_detail_screen.dart';

class ExploreFilterRequest {
  final String? query;
  final String? category;
  final String? releaseStatus;
  final bool vipOnly;
  final int version;

  const ExploreFilterRequest({
    this.query,
    this.category,
    this.releaseStatus,
    this.vipOnly = false,
    this.version = 0,
  });
}

class ExploreScreen extends StatefulWidget {
  final ValueNotifier<ExploreFilterRequest>? filterNotifier;

  const ExploreScreen({super.key, this.filterNotifier});

  @override
  State<ExploreScreen> createState() => _ExploreScreenState();
}

class _ExploreScreenState extends State<ExploreScreen> {
  final TextEditingController _searchCtrl = TextEditingController();
  Timer? _debounce;

  static const List<String> _defaultCategories = [
    'All',
    'Mystery',
    'Science',
    'Technology',
    'History',
    'Fiction',
  ];

  static const List<(String, String?)> _statusOptions = [
    ('All Status', null),
    ('Releasing', 'ONGOING'),
    ('Finished', 'COMPLETED'),
    ('Hiatus', 'HIATUS'),
  ];

  String _selectedCategory = 'All';
  String? _selectedReleaseStatus;
  bool _vipOnly = false;
  bool _loading = true;
  String? _error;
  List<AudiobookSummary> _results = [];
  List<String> _categories = List<String>.from(_defaultCategories);

  @override
  void initState() {
    super.initState();
    widget.filterNotifier?.addListener(_onExternalFilter);
    _load();
  }

  @override
  void didUpdateWidget(covariant ExploreScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.filterNotifier != widget.filterNotifier) {
      oldWidget.filterNotifier?.removeListener(_onExternalFilter);
      widget.filterNotifier?.addListener(_onExternalFilter);
    }
  }

  @override
  void dispose() {
    widget.filterNotifier?.removeListener(_onExternalFilter);
    _debounce?.cancel();
    _searchCtrl.dispose();
    super.dispose();
  }

  void _onExternalFilter() {
    final req = widget.filterNotifier?.value;
    if (req == null) return;
    setState(() {
      if (req.query != null) {
        _searchCtrl.text = req.query!;
      }
      _selectedCategory = (req.category == null || req.category!.isEmpty)
          ? 'All'
          : req.category!;
      _selectedReleaseStatus = req.releaseStatus;
      _vipOnly = req.vipOnly;
      if (_selectedCategory != 'All' &&
          !_categories.contains(_selectedCategory)) {
        _categories = [..._categories, _selectedCategory];
      }
    });
    _load();
  }

  void _onQueryChanged(String _) {
    setState(() {});
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 300), _load);
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    final api = context.read<ApiClient>();
    try {
      final books = await api.searchBooks(
        category: _selectedCategory == 'All' ? null : _selectedCategory,
        vipOnly: _vipOnly ? true : null,
        releaseStatus: _selectedReleaseStatus,
        query: _searchCtrl.text.trim().isEmpty ? null : _searchCtrl.text.trim(),
      );
      if (!mounted) return;
      final mergedCategories = <String>{..._categories};
      for (final b in books) {
        if (b.category.trim().isNotEmpty) {
          mergedCategories.add(b.category.trim());
        }
      }
      setState(() {
        _results = books;
        _categories = mergedCategories.toList();
      });
    } catch (err) {
      if (!mounted) return;
      setState(() => _error = api.extractError(err));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _openBook(String bookId) {
    Navigator.of(context).push(
      MaterialPageRoute(builder: (_) => BookDetailScreen(bookId: bookId)),
    );
  }

  @override
  Widget build(BuildContext context) {
    final bottomInset = MediaQuery.of(context).padding.bottom + 112;

    return SafeArea(
      bottom: false,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 14, 20, 12),
            child: Row(
              children: [
                const Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        'Explore',
                        style: TextStyle(
                          fontSize: 28,
                          fontWeight: FontWeight.w800,
                          letterSpacing: -0.5,
                          color: AppTheme.textPrimary,
                        ),
                      ),
                      SizedBox(height: 2),
                      Text(
                        'Browse published audiobooks & genres',
                        style: TextStyle(
                          fontSize: 13,
                          color: AppTheme.textMuted,
                        ),
                      ),
                    ],
                  ),
                ),
                LiquidGlassIconButton(
                  icon: Icons.refresh_rounded,
                  tooltip: 'Refresh catalog',
                  onPressed: _load,
                ),
              ],
            ),
          ),
          // Frosted search row + VIP toggle square button
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 20),
            child: Row(
              children: [
                Expanded(
                  child: LiquidGlassCard(
                    borderRadius: 999,
                    padding: const EdgeInsets.symmetric(horizontal: 14),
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
                            onChanged: _onQueryChanged,
                            onSubmitted: (_) => _load(),
                            style: const TextStyle(
                              color: AppTheme.textPrimary,
                              fontSize: 14,
                            ),
                            decoration: const InputDecoration(
                              hintText: 'Search titles, authors...',
                              hintStyle: TextStyle(color: AppTheme.textMuted),
                              border: InputBorder.none,
                              enabledBorder: InputBorder.none,
                              focusedBorder: InputBorder.none,
                              filled: false,
                              contentPadding:
                                  EdgeInsets.symmetric(vertical: 13),
                            ),
                          ),
                        ),
                        if (_searchCtrl.text.isNotEmpty)
                          GestureDetector(
                            onTap: () {
                              _searchCtrl.clear();
                              _load();
                            },
                            child: const Icon(
                              Icons.close_rounded,
                              size: 18,
                              color: AppTheme.textSecondary,
                            ),
                          ),
                      ],
                    ),
                  ),
                ),
                const SizedBox(width: 10),
                LiquidGlassIconButton(
                  icon: _vipOnly
                      ? Icons.workspace_premium_rounded
                      : Icons.tune_rounded,
                  tooltip: _vipOnly ? 'Showing VIP only' : 'Filter VIP only',
                  size: 46,
                  borderRadius: 16,
                  fillColor: _vipOnly ? AppTheme.primary : Colors.white,
                  iconColor:
                      _vipOnly ? const Color(0xFFFDE68A) : AppTheme.textPrimary,
                  onPressed: () {
                    setState(() => _vipOnly = !_vipOnly);
                    _load();
                  },
                ),
              ],
            ),
          ),
          const SizedBox(height: 14),
          // Category filter pills
          SizedBox(
            height: 40,
            child: ListView.separated(
              padding: const EdgeInsets.symmetric(horizontal: 20),
              scrollDirection: Axis.horizontal,
              itemCount: _categories.length,
              separatorBuilder: (_, __) => const SizedBox(width: 8),
              itemBuilder: (_, idx) {
                final cat = _categories[idx];
                return LiquidGlassPill(
                  label: cat,
                  selected: _selectedCategory == cat,
                  onTap: () {
                    setState(() => _selectedCategory = cat);
                    _load();
                  },
                );
              },
            ),
          ),
          const SizedBox(height: 8),
          // Release status filter pills (Releasing / Finished / Hiatus)
          SizedBox(
            height: 36,
            child: ListView.separated(
              padding: const EdgeInsets.symmetric(horizontal: 20),
              scrollDirection: Axis.horizontal,
              itemCount: _statusOptions.length,
              separatorBuilder: (_, __) => const SizedBox(width: 8),
              itemBuilder: (_, idx) {
                final (label, value) = _statusOptions[idx];
                return LiquidGlassPill(
                  label: label,
                  padding:
                      const EdgeInsets.symmetric(horizontal: 14, vertical: 6),
                  selected: _selectedReleaseStatus == value,
                  onTap: () {
                    setState(() => _selectedReleaseStatus = value);
                    _load();
                  },
                );
              },
            ),
          ),
          const SizedBox(height: 12),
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
                                Text(
                                  _error!,
                                  textAlign: TextAlign.center,
                                  style: const TextStyle(color: Colors.white),
                                ),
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
                    : _results.isEmpty
                        ? Center(
                            child: Padding(
                              padding: const EdgeInsets.all(24),
                              child: LiquidGlassCard(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 28,
                                  vertical: 24,
                                ),
                                child: Column(
                                  mainAxisSize: MainAxisSize.min,
                                  children: [
                                    const Icon(
                                      Icons.search_off_rounded,
                                      size: 42,
                                      color: AppTheme.textSecondary,
                                    ),
                                    const SizedBox(height: 10),
                                    const Text(
                                      'No audiobooks found',
                                      style: TextStyle(
                                        fontWeight: FontWeight.w700,
                                        fontSize: 16,
                                      ),
                                    ),
                                    const SizedBox(height: 4),
                                    const Text(
                                      'Try a different keyword or clear filters.',
                                      textAlign: TextAlign.center,
                                      style: TextStyle(
                                        color: AppTheme.textMuted,
                                        fontSize: 13,
                                      ),
                                    ),
                                    const SizedBox(height: 14),
                                    OutlinedButton(
                                      onPressed: () {
                                        _searchCtrl.clear();
                                        setState(() {
                                          _selectedCategory = 'All';
                                          _selectedReleaseStatus = null;
                                          _vipOnly = false;
                                        });
                                        _load();
                                      },
                                      child: const Text('Clear Filters'),
                                    ),
                                  ],
                                ),
                              ),
                            ),
                          )
                        : RefreshIndicator(
                            onRefresh: _load,
                            child: ListView.builder(
                              padding: EdgeInsets.fromLTRB(
                                  20, 4, 20, bottomInset),
                              itemCount: _results.length,
                              itemBuilder: (_, idx) {
                                final book = _results[idx];
                                return _ExploreBookRow(
                                  book: book,
                                  index: idx,
                                  onTap: () => _openBook(book.id),
                                );
                              },
                            ),
                          ),
          ),
        ],
      ),
    );
  }
}

class _ExploreBookRow extends StatelessWidget {
  final AudiobookSummary book;
  final int index;
  final VoidCallback onTap;

  const _ExploreBookRow({
    required this.book,
    required this.index,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return LiquidGlassCard(
      margin: const EdgeInsets.only(bottom: 12),
      padding: const EdgeInsets.all(10),
      borderRadius: 20,
      onTap: onTap,
      child: Row(
        children: [
          CoverArtBox(
            coverUrl: book.coverUrl,
            width: 58,
            height: 58,
            borderRadius: 14,
            seedIndex: index,
            showVipBadge: book.vipOnly,
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  book.title,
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
                  '${book.author} · ${book.category}',
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    color: AppTheme.textSecondary,
                    fontSize: 12.5,
                  ),
                ),
                const SizedBox(height: 4),
                Wrap(
                  spacing: 6,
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
                      includeReleased: true,
                    ),
                    Text(
                      formatDuration(Duration(seconds: book.totalDurationSec)),
                      style: const TextStyle(
                        color: AppTheme.textMuted,
                        fontSize: 11,
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
          const SizedBox(width: 10),
          LiquidGlassPlayButton(
            size: 38,
            filledAccent: !book.vipOnly,
            onTap: onTap,
          ),
        ],
      ),
    );
  }
}
