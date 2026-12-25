import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../core/api_client.dart';
import '../../core/auth_state.dart';
import '../../core/glass_widgets.dart';
import '../../core/models.dart';
import '../../core/theme.dart';
import '../book_detail/book_detail_screen.dart';
import '../settings/user_settings_screen.dart';

class VipScreen extends StatefulWidget {
  const VipScreen({super.key});

  @override
  State<VipScreen> createState() => _VipScreenState();
}

class _VipScreenState extends State<VipScreen> {
  List<VipPackageModel> _packages = [];
  List<AudiobookSummary> _vipPicks = [];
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
        api.getVipPackages(),
        api.getVipPicks(),
      ]);
      if (!mounted) return;
      setState(() {
        _packages = results[0] as List<VipPackageModel>;
        _vipPicks = results[1] as List<AudiobookSummary>;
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

  void _showGrantInfo(VipPackageModel pkg) {
    showDialog<void>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Row(
          children: [
            const Icon(Icons.workspace_premium_rounded, color: AppTheme.vipGold),
            const SizedBox(width: 8),
            Expanded(child: Text(pkg.name)),
          ],
        ),
        content: Text(
          '${pkg.description ?? 'Unlock all VIP audiobooks and exclusive chapters.'}\n\n'
          'Plan rate: \$${(pkg.priceCents / 100).toStringAsFixed(2)} ${pkg.currency} for ${pkg.durationDays} days.\n\n'
          'VIP access is currently activated by platform administrators.',
          style: const TextStyle(color: AppTheme.textSecondary, height: 1.45),
        ),
        actions: [
          ElevatedButton(
            onPressed: () => Navigator.of(ctx).pop(),
            child: const Text('Got it'),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final user = context.watch<AuthState>().user;
    final bottomInset = MediaQuery.of(context).padding.bottom + 112;

    return SafeArea(
      bottom: false,
      child: RefreshIndicator(
        onRefresh: _load,
        child: ListView(
          padding: EdgeInsets.fromLTRB(20, 14, 20, bottomInset),
          children: [
            Row(
              children: [
                const Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        'VIP Access',
                        style: TextStyle(
                          fontSize: 28,
                          fontWeight: FontWeight.w800,
                          letterSpacing: -0.5,
                        ),
                      ),
                      SizedBox(height: 2),
                      Text(
                        'Unlock exclusive audiobooks & chapters',
                        style: TextStyle(
                          fontSize: 13,
                          color: AppTheme.textMuted,
                        ),
                      ),
                    ],
                  ),
                ),
                LiquidGlassIconButton(
                  icon: Icons.settings_rounded,
                  tooltip: 'User settings',
                  onPressed: () => Navigator.of(context).push(
                    MaterialPageRoute(
                        builder: (_) => const UserSettingsScreen()),
                  ),
                ),
                const SizedBox(width: 8),
                LiquidGlassIconButton(
                  icon: Icons.refresh_rounded,
                  tooltip: 'Refresh VIP info',
                  onPressed: _load,
                ),
              ],
            ),
            const SizedBox(height: 18),
            // Hero membership status card
            LiquidGlassCard(
              borderRadius: 24,
              padding: const EdgeInsets.all(20),
              tintColor:
                  user?.vipActive == true ? const Color(0xFF9F6CFF) : Colors.white,
              borderColor: user?.vipActive == true
                  ? const Color(0x997FD0FF)
                  : AppTheme.glassBorderStrong,
              child: Row(
                children: [
                  UserAvatarCircle(
                    user: user,
                    size: 58,
                    showVipStar: user?.vipActive ?? false,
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
                                user?.vipActive == true
                                    ? user!.displayName
                                    : 'Free Listener',
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 19,
                                  fontWeight: FontWeight.w800,
                                ),
                              ),
                            ),
                            if (user?.vipActive == true) ...[
                              const SizedBox(width: 7),
                              const LiquidVipStarMark(size: 20),
                            ],
                          ],
                        ),
                        const SizedBox(height: 4),
                        Text(
                          user?.vipActive == true
                              ? (user?.vipExpiresAt != null
                                  ? 'Full access until ${user!.vipExpiresAt!.toLocal().toString().split(' ').first}'
                                  : 'Unlimited VIP streaming enabled')
                              : 'Upgrade to listen to every locked chapter and early release.',
                          style: const TextStyle(
                            color: AppTheme.textSecondary,
                            fontSize: 12.5,
                            height: 1.35,
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 24),
            if (_loading)
              const Padding(
                padding: EdgeInsets.symmetric(vertical: 40),
                child: Center(child: CircularProgressIndicator()),
              )
            else if (_error != null)
              LiquidGlassCard(
                padding: const EdgeInsets.all(18),
                child: Text(
                  _error!,
                  textAlign: TextAlign.center,
                  style: const TextStyle(color: Colors.white),
                ),
              )
            else ...[
              const Text(
                'Available Plans',
                style: TextStyle(fontSize: 18, fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 12),
              if (_packages.isEmpty)
                const LiquidGlassCard(
                  padding: EdgeInsets.all(18),
                  child: Text(
                    'No VIP packages configured yet.',
                    style: TextStyle(color: AppTheme.textMuted),
                  ),
                )
              else
                ..._packages.asMap().entries.map((entry) {
                  final idx = entry.key;
                  final pkg = entry.value;
                  final featured = idx == 1 || (_packages.length == 1 && idx == 0);
                  return LiquidGlassCard(
                    margin: const EdgeInsets.only(bottom: 12),
                    borderRadius: 22,
                    padding: const EdgeInsets.all(16),
                    tintColor: featured ? const Color(0xFFB18CFF) : Colors.white,
                    borderColor: featured
                        ? Colors.white.withValues(alpha: 0.72)
                        : AppTheme.glassBorder,
                    onTap: () => _showGrantInfo(pkg),
                    child: Row(
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Row(
                                children: [
                                  Flexible(
                                    child: Text(
                                      pkg.name,
                                      style: const TextStyle(
                                        fontWeight: FontWeight.w800,
                                        fontSize: 16,
                                      ),
                                    ),
                                  ),
                                  if (featured) ...[
                                    const SizedBox(width: 8),
                                    const LiquidVipBadge(label: 'POPULAR'),
                                  ],
                                ],
                              ),
                              if (pkg.description != null &&
                                  pkg.description!.isNotEmpty) ...[
                                const SizedBox(height: 4),
                                Text(
                                  pkg.description!,
                                  style: const TextStyle(
                                    color: AppTheme.textSecondary,
                                    fontSize: 12.5,
                                  ),
                                ),
                              ],
                              const SizedBox(height: 6),
                              Text(
                                '${pkg.durationDays} days access',
                                style: const TextStyle(
                                  color: AppTheme.textMuted,
                                  fontSize: 11.5,
                                ),
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(width: 12),
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 14,
                            vertical: 9,
                          ),
                          decoration: BoxDecoration(
                            gradient: featured
                                ? AppTheme.primaryGradient
                                : AppTheme.pinkGlowGradient,
                            borderRadius: BorderRadius.circular(14),
                            border: Border.all(
                              color: Colors.white.withValues(alpha: 0.55),
                            ),
                          ),
                          child: Text(
                            '\$${(pkg.priceCents / 100).toStringAsFixed(2)}',
                            style: const TextStyle(
                              fontWeight: FontWeight.w800,
                              fontSize: 14,
                              color: Colors.white,
                            ),
                          ),
                        ),
                      ],
                    ),
                  );
                }),
              const SizedBox(height: 16),
              const Text(
                'VIP Exclusives',
                style: TextStyle(fontSize: 18, fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 12),
              if (_vipPicks.isEmpty)
                const LiquidGlassCard(
                  padding: EdgeInsets.all(18),
                  child: Text(
                    'No VIP-exclusive titles yet.',
                    style: TextStyle(color: AppTheme.textMuted),
                  ),
                )
              else
                ..._vipPicks.asMap().entries.map((entry) {
                  final idx = entry.key;
                  final book = entry.value;
                  return LiquidGlassCard(
                    margin: const EdgeInsets.only(bottom: 12),
                    padding: const EdgeInsets.all(10),
                    borderRadius: 20,
                    onTap: () => _openBook(book.id),
                    child: Row(
                      children: [
                        CoverArtBox(
                          coverUrl: book.coverUrl,
                          width: 56,
                          height: 56,
                          borderRadius: 14,
                          seedIndex: idx + 1,
                          showVipBadge: true,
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
                                ],
                              ),
                            ],
                          ),
                        ),
                        LiquidGlassPlayButton(
                          size: 36,
                          filledAccent: true,
                          onTap: () => _openBook(book.id),
                        ),
                      ],
                    ),
                  );
                }),
            ],
          ],
        ),
      ),
    );
  }
}
