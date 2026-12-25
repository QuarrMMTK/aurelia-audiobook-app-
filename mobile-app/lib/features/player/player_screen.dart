import 'dart:ui';
import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../core/api_client.dart';
import '../../core/constants.dart';
import '../../core/glass_widgets.dart';
import '../../core/theme.dart';
import '../../services/audio_player_handler.dart';
import '../book_detail/book_detail_screen.dart';

class PlayerScreen extends StatefulWidget {
  const PlayerScreen({super.key});

  @override
  State<PlayerScreen> createState() => _PlayerScreenState();
}

class _PlayerScreenState extends State<PlayerScreen> {
  String? _loadedBookId;
  bool _favorited = false;
  bool _favoriteBusy = false;

  void _syncFavoriteState(String? bookId) {
    if (bookId == null || bookId == _loadedBookId) return;
    _loadedBookId = bookId;
    final api = context.read<ApiClient>();
    api.getBookDetail(bookId).then((detail) {
      if (!mounted || _loadedBookId != bookId) return;
      setState(() => _favorited = detail.favorited);
    }).catchError((_) {
      // Non-fatal: heart still allows toggling if detail fails transiently.
    });
  }

  Future<void> _toggleFavorite(String? bookId) async {
    if (bookId == null || _favoriteBusy) return;
    final api = context.read<ApiClient>();
    setState(() => _favoriteBusy = true);
    try {
      if (_favorited) {
        await api.removeFavorite(bookId);
      } else {
        await api.addFavorite(bookId);
      }
      if (mounted) setState(() => _favorited = !_favorited);
    } catch (err) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(api.extractError(err))),
        );
      }
    } finally {
      if (mounted) setState(() => _favoriteBusy = false);
    }
  }

  void _showSleepTimerSheet(
      BuildContext context, AudiobookPlayerHandler handler) {
    showModalBottomSheet<void>(
      context: context,
      builder: (ctx) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const ListTile(
              title: Text(
                'Sleep Timer',
                style: TextStyle(fontWeight: FontWeight.w800, fontSize: 17),
              ),
            ),
            ListTile(
              leading: const Icon(Icons.timer_off_outlined),
              title: const Text('Off'),
              onTap: () {
                handler.startSleepTimer(null);
                Navigator.of(ctx).pop();
              },
            ),
            ...AppConstants.sleepTimerPresets.map(
              (preset) => ListTile(
                leading: const Icon(Icons.bedtime_outlined),
                title: Text('${preset.inMinutes} minutes'),
                onTap: () {
                  handler.startSleepTimer(preset);
                  Navigator.of(ctx).pop();
                },
              ),
            ),
          ],
        ),
      ),
    );
  }

  void _showSpeedSheet(BuildContext context, AudiobookPlayerHandler handler) {
    showModalBottomSheet<void>(
      context: context,
      builder: (ctx) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 18, 20, 20),
          child: ValueListenableBuilder<double>(
            valueListenable: handler.playbackSpeed,
            builder: (context, speed, _) {
              return Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Text(
                    'Playback Speed',
                    style: TextStyle(fontWeight: FontWeight.w800, fontSize: 17),
                  ),
                  const SizedBox(height: 14),
                  Wrap(
                    spacing: 10,
                    runSpacing: 10,
                    children: AppConstants.playbackSpeeds.map((s) {
                      return LiquidGlassPill(
                        label: '${s}x',
                        selected: (speed - s).abs() < 0.01,
                        onTap: () {
                          handler.setSpeed(s);
                          Navigator.of(ctx).pop();
                        },
                      );
                    }).toList(),
                  ),
                ],
              );
            },
          ),
        ),
      ),
    );
  }

  void _showMoreMenu(
    BuildContext context,
    AudiobookPlayerHandler handler,
    String? bookId,
  ) {
    showModalBottomSheet<void>(
      context: context,
      builder: (ctx) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(
              leading: const Icon(Icons.speed_rounded),
              title: const Text('Playback speed'),
              onTap: () {
                Navigator.of(ctx).pop();
                _showSpeedSheet(context, handler);
              },
            ),
            ListTile(
              leading: const Icon(Icons.bedtime_outlined),
              title: const Text('Sleep timer'),
              onTap: () {
                Navigator.of(ctx).pop();
                _showSleepTimerSheet(context, handler);
              },
            ),
            if (bookId != null)
              ListTile(
                leading: const Icon(Icons.queue_music_rounded),
                title: const Text('View chapters & book'),
                onTap: () {
                  Navigator.of(ctx).pop();
                  Navigator.of(context).push(
                    MaterialPageRoute(
                      builder: (_) => BookDetailScreen(bookId: bookId),
                    ),
                  );
                },
              ),
          ],
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final handler = context.watch<AudiobookPlayerHandler>();

    return Scaffold(
      backgroundColor: AppTheme.bgDeep,
      body: LiquidGlassBackground(
        variant: LiquidBackdropVariant.player,
        child: SafeArea(
          child: ValueListenableBuilder<String?>(
            valueListenable: handler.activeBookId,
            builder: (context, bookId, _) {
              WidgetsBinding.instance.addPostFrameCallback((_) {
                _syncFavoriteState(bookId);
              });

              return StreamBuilder(
                stream: handler.mediaItem,
                builder: (context, mediaSnap) {
                  final item = mediaSnap.data;
                  return Padding(
                    padding: const EdgeInsets.fromLTRB(22, 10, 22, 18),
                    child: Column(
                      children: [
                        // Minimal top header mirroring the reference center screen
                        Row(
                          children: [
                            LiquidGlassIconButton(
                              icon: Icons.keyboard_arrow_down_rounded,
                              iconSize: 26,
                              tooltip: 'Close player',
                              onPressed: () => Navigator.of(context).pop(),
                            ),
                            Expanded(
                              child: Column(
                                children: [
                                  const Text(
                                    'Now Playing',
                                    style: TextStyle(
                                      fontSize: 15,
                                      fontWeight: FontWeight.w700,
                                      color: Colors.white,
                                    ),
                                  ),
                                  if (item?.album != null &&
                                      item!.album!.isNotEmpty)
                                    Text(
                                      item.album!,
                                      maxLines: 1,
                                      overflow: TextOverflow.ellipsis,
                                      style: const TextStyle(
                                        fontSize: 12,
                                        color: AppTheme.textSecondary,
                                      ),
                                    ),
                                ],
                              ),
                            ),
                            LiquidGlassIconButton(
                              icon: Icons.more_vert_rounded,
                              tooltip: 'More controls',
                              onPressed: () =>
                                  _showMoreMenu(context, handler, bookId),
                            ),
                          ],
                        ),
                        const Spacer(),
                        // Large glowing rounded-square artwork frame
                        LayoutBuilder(
                          builder: (context, constraints) {
                            final artSize = constraints.maxWidth
                                .clamp(220.0, 300.0);
                            return Container(
                              width: artSize,
                              height: artSize,
                              decoration: BoxDecoration(
                                borderRadius: BorderRadius.circular(28),
                                boxShadow: [
                                  BoxShadow(
                                    color: const Color(0xFF9C4BFF)
                                        .withValues(alpha: 0.45),
                                    blurRadius: 36,
                                    offset: const Offset(0, 16),
                                  ),
                                  BoxShadow(
                                    color: const Color(0xFFF24998)
                                        .withValues(alpha: 0.25),
                                    blurRadius: 24,
                                    offset: const Offset(-8, 8),
                                  ),
                                ],
                              ),
                              child: CoverArtBox(
                                coverUrl: item?.artUri?.toString(),
                                width: artSize,
                                height: artSize,
                                borderRadius: 28,
                                fallbackIcon: Icons.headphones_rounded,
                              ),
                            );
                          },
                        ),
                        const Spacer(),
                        // Track info row + circular frosted Heart button
                        Row(
                          children: [
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    item?.title ?? 'Nothing Playing',
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: const TextStyle(
                                      fontSize: 23,
                                      fontWeight: FontWeight.w800,
                                      letterSpacing: -0.4,
                                      color: Colors.white,
                                    ),
                                  ),
                                  const SizedBox(height: 4),
                                  Text(
                                    [item?.artist, item?.album]
                                        .where((s) => s != null && s.isNotEmpty)
                                        .join(' · '),
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: const TextStyle(
                                      fontSize: 14,
                                      color: AppTheme.textSecondary,
                                    ),
                                  ),
                                ],
                              ),
                            ),
                            const SizedBox(width: 12),
                            LiquidGlassIconButton(
                              icon: _favorited
                                  ? Icons.favorite_rounded
                                  : Icons.favorite_border_rounded,
                              iconColor: _favorited
                                  ? const Color(0xFFFF6BA8)
                                  : Colors.white,
                              size: 46,
                              tooltip: _favorited
                                  ? 'Remove favorite'
                                  : 'Add to favorites',
                              onPressed: bookId == null
                                  ? null
                                  : () => _toggleFavorite(bookId),
                            ),
                          ],
                        ),
                        const SizedBox(height: 22),
                        // Glowing magenta-pink scrubber
                        StreamBuilder<Duration>(
                          stream: handler.positionStream,
                          builder: (context, posSnap) {
                            final pos = posSnap.data ?? Duration.zero;
                            return StreamBuilder<Duration?>(
                              stream: handler.durationStream,
                              builder: (context, durSnap) {
                                final dur = durSnap.data ??
                                    item?.duration ??
                                    Duration.zero;
                                final maxMs = dur.inMilliseconds > 0
                                    ? dur.inMilliseconds
                                    : 1;
                                final valueMs = pos.inMilliseconds
                                    .clamp(0, maxMs)
                                    .toDouble();
                                return Column(
                                  children: [
                                    SliderTheme(
                                      data: SliderTheme.of(context).copyWith(
                                        trackHeight: 4.5,
                                        activeTrackColor: AppTheme.accentPink,
                                        inactiveTrackColor: Colors.white
                                            .withValues(alpha: 0.28),
                                        thumbColor: AppTheme.accentPink,
                                        overlayColor: AppTheme.accentPink
                                            .withValues(alpha: 0.24),
                                        thumbShape: const _GlowingThumbShape(
                                          enabledThumbRadius: 7.5,
                                        ),
                                      ),
                                      child: Slider(
                                        value: valueMs,
                                        max: maxMs.toDouble(),
                                        onChanged: (val) => handler.seek(
                                          Duration(milliseconds: val.round()),
                                        ),
                                      ),
                                    ),
                                    Padding(
                                      padding: const EdgeInsets.symmetric(
                                          horizontal: 6),
                                      child: Row(
                                        mainAxisAlignment:
                                            MainAxisAlignment.spaceBetween,
                                        children: [
                                          Text(
                                            formatDuration(pos),
                                            style: const TextStyle(
                                              color: AppTheme.textSecondary,
                                              fontSize: 12,
                                              fontWeight: FontWeight.w500,
                                            ),
                                          ),
                                          Text(
                                            formatDuration(dur),
                                            style: const TextStyle(
                                              color: AppTheme.textSecondary,
                                              fontSize: 12,
                                              fontWeight: FontWeight.w500,
                                            ),
                                          ),
                                        ],
                                      ),
                                    ),
                                  ],
                                );
                              },
                            );
                          },
                        ),
                        const SizedBox(height: 18),
                        // 5-button transport row with prominent glowing white-lavender Pause/Play button
                        Row(
                          mainAxisAlignment: MainAxisAlignment.spaceBetween,
                          children: [
                            ValueListenableBuilder<double>(
                              valueListenable: handler.playbackSpeed,
                              builder: (context, speed, _) {
                                return TextButton(
                                  onPressed: () =>
                                      _showSpeedSheet(context, handler),
                                  style: TextButton.styleFrom(
                                    minimumSize: const Size(48, 44),
                                    padding: EdgeInsets.zero,
                                  ),
                                  child: Text(
                                    '${speed}x',
                                    style: const TextStyle(
                                      color: AppTheme.textSecondary,
                                      fontSize: 13.5,
                                      fontWeight: FontWeight.w700,
                                    ),
                                  ),
                                );
                              },
                            ),
                            IconButton(
                              iconSize: 34,
                              color: Colors.white,
                              tooltip: 'Rewind 15s',
                              icon: const Icon(Icons.replay_10_rounded),
                              onPressed: handler.rewind,
                            ),
                            StreamBuilder<bool>(
                              stream: handler.playingStream,
                              builder: (context, playingSnap) {
                                final isPlaying = playingSnap.data ?? false;
                                return GestureDetector(
                                  onTap: () => isPlaying
                                      ? handler.pause()
                                      : handler.play(),
                                  child: Container(
                                    width: 76,
                                    height: 76,
                                    decoration: BoxDecoration(
                                      shape: BoxShape.circle,
                                      gradient: AppTheme.playerButtonGradient,
                                      boxShadow: [
                                        BoxShadow(
                                          color: Colors.white
                                              .withValues(alpha: 0.48),
                                          blurRadius: 24,
                                          spreadRadius: 1,
                                        ),
                                        BoxShadow(
                                          color: const Color(0xFF6B52FF)
                                              .withValues(alpha: 0.45),
                                          blurRadius: 24,
                                          offset: const Offset(0, 10),
                                        ),
                                      ],
                                    ),
                                    child: Icon(
                                      isPlaying
                                          ? Icons.pause_rounded
                                          : Icons.play_arrow_rounded,
                                      size: 40,
                                      color: const Color(0xFF4E46C8),
                                    ),
                                  ),
                                );
                              },
                            ),
                            IconButton(
                              iconSize: 34,
                              color: Colors.white,
                              tooltip: 'Forward 30s',
                              icon: const Icon(Icons.forward_30_rounded),
                              onPressed: handler.fastForward,
                            ),
                            ValueListenableBuilder<Duration?>(
                              valueListenable: handler.sleepRemaining,
                              builder: (context, remaining, _) {
                                return IconButton(
                                  iconSize: 24,
                                  color: remaining != null
                                      ? const Color(0xFFFDE68A)
                                      : AppTheme.textSecondary,
                                  tooltip: 'Sleep timer',
                                  icon: Icon(
                                    remaining != null
                                        ? Icons.bedtime_rounded
                                        : Icons.bedtime_outlined,
                                  ),
                                  onPressed: () =>
                                      _showSleepTimerSheet(context, handler),
                                );
                              },
                            ),
                          ],
                        ),
                        const SizedBox(height: 6),
                        const Text(
                          '-15s  ·  Playback Controls  ·  +30s',
                          style: TextStyle(
                            color: AppTheme.textMuted,
                            fontSize: 11,
                          ),
                        ),
                        const SizedBox(height: 22),
                        // Bottom rounded-rectangle frosted glass utility dock (3 actions)
                        ClipRRect(
                          borderRadius: BorderRadius.circular(24),
                          child: BackdropFilter(
                            filter: ImageFilter.blur(sigmaX: 20, sigmaY: 20),
                            child: Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 16,
                                vertical: 10,
                              ),
                              decoration: BoxDecoration(
                                borderRadius: BorderRadius.circular(24),
                                gradient: LinearGradient(
                                  begin: Alignment.topLeft,
                                  end: Alignment.bottomRight,
                                  colors: [
                                    Colors.white.withValues(alpha: 0.24),
                                    Colors.white.withValues(alpha: 0.12),
                                  ],
                                ),
                                border: Border.all(
                                  color: Colors.white.withValues(alpha: 0.42),
                                ),
                              ),
                              child: Row(
                                mainAxisAlignment:
                                    MainAxisAlignment.spaceAround,
                                children: [
                                  _UtilityDockButton(
                                    icon: Icons.tune_rounded,
                                    label: 'Speed',
                                    onTap: () =>
                                        _showSpeedSheet(context, handler),
                                  ),
                                  ValueListenableBuilder<Duration?>(
                                    valueListenable: handler.sleepRemaining,
                                    builder: (context, remaining, _) {
                                      return _UtilityDockButton(
                                        icon: Icons.bedtime_rounded,
                                        label: remaining != null
                                            ? formatDuration(remaining)
                                            : 'Sleep',
                                        active: remaining != null,
                                        onTap: () => _showSleepTimerSheet(
                                            context, handler),
                                      );
                                    },
                                  ),
                                  _UtilityDockButton(
                                    icon: Icons.queue_music_rounded,
                                    label: 'Chapters',
                                    onTap: bookId == null
                                        ? null
                                        : () => Navigator.of(context).push(
                                              MaterialPageRoute(
                                                builder: (_) =>
                                                    BookDetailScreen(
                                                        bookId: bookId),
                                              ),
                                            ),
                                  ),
                                ],
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  );
                },
              );
            },
          ),
        ),
      ),
    );
  }
}

class _UtilityDockButton extends StatelessWidget {
  final IconData icon;
  final String label;
  final VoidCallback? onTap;
  final bool active;

  const _UtilityDockButton({
    required this.icon,
    required this.label,
    required this.onTap,
    this.active = false,
  });

  @override
  Widget build(BuildContext context) {
    final color = active
        ? const Color(0xFFFDE68A)
        : (onTap == null ? AppTheme.textMuted : Colors.white);
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(14),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 6),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 20, color: color),
            const SizedBox(width: 6),
            Text(
              label,
              style: TextStyle(
                color: color,
                fontSize: 12.5,
                fontWeight: FontWeight.w600,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _GlowingThumbShape extends SliderComponentShape {
  final double enabledThumbRadius;

  const _GlowingThumbShape({this.enabledThumbRadius = 7.5});

  @override
  Size getPreferredSize(bool isEnabled, bool isDiscrete) =>
      Size.fromRadius(enabledThumbRadius + 5);

  @override
  void paint(
    PaintingContext context,
    Offset center, {
    required Animation<double> activationAnimation,
    required Animation<double> enableAnimation,
    required bool isDiscrete,
    required TextPainter labelPainter,
    required RenderBox parentBox,
    required SliderThemeData sliderTheme,
    required TextDirection textDirection,
    required double value,
    required double textScaleFactor,
    required Size sizeWithOverflow,
  }) {
    final canvas = context.canvas;
    // Soft neon magenta halo
    canvas.drawCircle(
      center,
      enabledThumbRadius + 6,
      Paint()
        ..color = AppTheme.accentPink.withValues(alpha: 0.36)
        ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 7),
    );
    // Core thumb circle
    canvas.drawCircle(
      center,
      enabledThumbRadius,
      Paint()..color = AppTheme.accentPink,
    );
    // Crisp specular white inner rim
    canvas.drawCircle(
      center,
      enabledThumbRadius - 2.6,
      Paint()..color = const Color(0xFFFFB5D8),
    );
  }
}
