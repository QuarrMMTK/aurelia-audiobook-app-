import 'dart:math' as math;
import 'dart:ui';
import 'package:flutter/material.dart';
import 'constants.dart';
import 'models.dart';
import 'theme.dart';

enum LiquidBackdropVariant { home, player, library, auth }

/// Ambient lavender-periwinkle-violet-magenta mesh backdrop matching the Liquid Glass UI.
class LiquidGlassBackground extends StatelessWidget {
  final Widget child;
  final LiquidBackdropVariant variant;

  const LiquidGlassBackground({
    super.key,
    required this.child,
    this.variant = LiquidBackdropVariant.home,
  });

  @override
  Widget build(BuildContext context) {
    final bool isPlayer = variant == LiquidBackdropVariant.player;
    final bool isLibrary = variant == LiquidBackdropVariant.library;

    return Stack(
      fit: StackFit.expand,
      children: [
        // Base smooth atmospheric gradient
        DecoratedBox(
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: isPlayer
                  ? const [
                      Color(0xFF9F96F4),
                      Color(0xFF7D67DE),
                      Color(0xFF5D69D8),
                      Color(0xFF97A4F5),
                    ]
                  : isLibrary
                      ? const [
                          Color(0xFF8B99EF),
                          Color(0xFF6670D8),
                          Color(0xFF5A65CE),
                          Color(0xFF939FF1),
                        ]
                      : const [
                          Color(0xFF9BA5F5),
                          Color(0xFF6E6FD8),
                          Color(0xFF596AD4),
                          Color(0xFF8EA1F2),
                        ],
            ),
          ),
        ),
        // Top-left luminous lavender-violet glow
        Positioned(
          top: isPlayer ? -110 : -80,
          left: isPlayer ? -70 : -90,
          child: _GlowOrb(
            size: 320,
            color: isPlayer
                ? const Color(0xFFD87BFF).withValues(alpha: 0.58)
                : const Color(0xFFC29BFF).withValues(alpha: 0.55),
          ),
        ),
        // Top-right deep cobalt-azure glow
        Positioned(
          top: isPlayer ? -40 : -30,
          right: -110,
          child: _GlowOrb(
            size: 340,
            color: const Color(0xFF3E78FF).withValues(alpha: 0.50),
          ),
        ),
        // Mid focal electric magenta/violet bloom
        Positioned(
          top: isPlayer ? 170 : 250,
          left: isPlayer ? 40 : -110,
          child: _GlowOrb(
            size: isPlayer ? 360 : 300,
            color: isPlayer
                ? const Color(0xFFF24998).withValues(alpha: 0.42)
                : const Color(0xFFB15DFF).withValues(alpha: 0.42),
          ),
        ),
        // Lower-right soft sky-indigo sheen
        Positioned(
          bottom: -100,
          right: -60,
          child: _GlowOrb(
            size: 340,
            color: isLibrary
                ? const Color(0xFF8A7BFF).withValues(alpha: 0.48)
                : const Color(0xFF71B3FF).withValues(alpha: 0.46),
          ),
        ),
        // Bottom-left gentle periwinkle lift
        Positioned(
          bottom: -80,
          left: -70,
          child: _GlowOrb(
            size: 280,
            color: const Color(0xFF5660D6).withValues(alpha: 0.45),
          ),
        ),
        // Subtle softening scrim so glass edges pop and white text stays crisp
        const DecoratedBox(
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topCenter,
              end: Alignment.bottomCenter,
              colors: [
                Color(0x140E0A38),
                Color(0x1F0E0A38),
                Color(0x2E0E0A38),
              ],
            ),
          ),
        ),
        child,
      ],
    );
  }
}

class _GlowOrb extends StatelessWidget {
  final double size;
  final Color color;

  const _GlowOrb({required this.size, required this.color});

  @override
  Widget build(BuildContext context) {
    return IgnorePointer(
      child: Container(
        width: size,
        height: size,
        decoration: BoxDecoration(
          shape: BoxShape.circle,
          gradient: RadialGradient(
            colors: [
              color,
              color.withValues(alpha: 0.0),
            ],
          ),
        ),
      ),
    );
  }
}

/// Frosted translucent card with backdrop blur, diagonal sheen, and specular hairline border.
class LiquidGlassCard extends StatelessWidget {
  final Widget child;
  final EdgeInsetsGeometry? padding;
  final EdgeInsetsGeometry? margin;
  final double borderRadius;
  final double blurSigma;
  final Color? tintColor;
  final Color? borderColor;
  final VoidCallback? onTap;
  final List<BoxShadow>? boxShadow;

  const LiquidGlassCard({
    super.key,
    required this.child,
    this.padding,
    this.margin,
    this.borderRadius = 22,
    this.blurSigma = 18,
    this.tintColor,
    this.borderColor,
    this.onTap,
    this.boxShadow,
  });

  @override
  Widget build(BuildContext context) {
    final radius = BorderRadius.circular(borderRadius);
    final base = tintColor ?? Colors.white;

    final decoration = BoxDecoration(
      borderRadius: radius,
      gradient: LinearGradient(
        begin: Alignment.topLeft,
        end: Alignment.bottomRight,
        colors: [
          base.withValues(alpha: 0.25),
          base.withValues(alpha: 0.12),
        ],
      ),
      border: Border.all(
        color: borderColor ?? AppTheme.glassBorder,
        width: 1,
      ),
    );

    final Widget inner = onTap != null
        ? Material(
            color: Colors.transparent,
            child: Ink(
              decoration: decoration,
              child: InkWell(
                onTap: onTap,
                borderRadius: radius,
                splashColor: Colors.white.withValues(alpha: 0.16),
                highlightColor: Colors.white.withValues(alpha: 0.08),
                child: Padding(
                  padding: padding ?? EdgeInsets.zero,
                  child: child,
                ),
              ),
            ),
          )
        : Container(
            padding: padding,
            decoration: decoration,
            child: child,
          );

    final Widget content = ClipRRect(
      borderRadius: radius,
      child: BackdropFilter(
        filter: ImageFilter.blur(sigmaX: blurSigma, sigmaY: blurSigma),
        child: inner,
      ),
    );

    return Container(
      margin: margin,
      decoration: BoxDecoration(
        borderRadius: radius,
        boxShadow: boxShadow ??
            const [
              BoxShadow(
                color: AppTheme.glassShadow,
                blurRadius: 20,
                offset: Offset(0, 8),
              ),
            ],
      ),
      child: content,
    );
  }
}

/// Circular or rounded-square frosted glass icon button.
class LiquidGlassIconButton extends StatelessWidget {
  final IconData icon;
  final VoidCallback? onPressed;
  final String? tooltip;
  final double size;
  final double iconSize;
  final double borderRadius;
  final Color iconColor;
  final Color? fillColor;
  final bool showBadge;

  const LiquidGlassIconButton({
    super.key,
    required this.icon,
    this.onPressed,
    this.tooltip,
    this.size = 42,
    this.iconSize = 20,
    this.borderRadius = 999,
    this.iconColor = AppTheme.textPrimary,
    this.fillColor,
    this.showBadge = false,
  });

  @override
  Widget build(BuildContext context) {
    final radius = BorderRadius.circular(borderRadius);
    final btn = ClipRRect(
      borderRadius: radius,
      child: BackdropFilter(
        filter: ImageFilter.blur(sigmaX: 16, sigmaY: 16),
        child: Material(
          color: Colors.transparent,
          child: Ink(
            width: size,
            height: size,
            decoration: BoxDecoration(
              borderRadius: radius,
              gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [
                  (fillColor ?? Colors.white).withValues(alpha: 0.28),
                  (fillColor ?? Colors.white).withValues(alpha: 0.14),
                ],
              ),
              border: Border.all(
                color: AppTheme.glassBorder,
                width: 1,
              ),
            ),
            child: InkWell(
              onTap: onPressed,
              borderRadius: radius,
              splashColor: Colors.white.withValues(alpha: 0.20),
              highlightColor: Colors.white.withValues(alpha: 0.10),
              child: Stack(
                alignment: Alignment.center,
                children: [
                  Icon(icon, size: iconSize, color: iconColor),
                  if (showBadge)
                    Positioned(
                      top: 9,
                      right: 10,
                      child: Container(
                        width: 7,
                        height: 7,
                        decoration: const BoxDecoration(
                          color: AppTheme.accentPink,
                          shape: BoxShape.circle,
                        ),
                      ),
                    ),
                ],
              ),
            ),
          ),
        ),
      ),
    );

    if (tooltip != null) {
      return Tooltip(message: tooltip!, child: btn);
    }
    return btn;
  }
}

/// Pill button used for segmented tabs and filter chips.
class LiquidGlassPill extends StatelessWidget {
  final String label;
  final bool selected;
  final VoidCallback onTap;
  final IconData? icon;
  final EdgeInsetsGeometry padding;

  const LiquidGlassPill({
    super.key,
    required this.label,
    required this.selected,
    required this.onTap,
    this.icon,
    this.padding = const EdgeInsets.symmetric(horizontal: 18, vertical: 9),
  });

  @override
  Widget build(BuildContext context) {
    final radius = BorderRadius.circular(999);
    return GestureDetector(
      onTap: onTap,
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 180),
        curve: Curves.easeOutCubic,
        padding: padding,
        decoration: BoxDecoration(
          borderRadius: radius,
          gradient: selected
              ? AppTheme.primaryGradient
              : LinearGradient(
                  begin: Alignment.topLeft,
                  end: Alignment.bottomRight,
                  colors: [
                    Colors.white.withValues(alpha: 0.20),
                    Colors.white.withValues(alpha: 0.10),
                  ],
                ),
          border: Border.all(
            color: selected
                ? Colors.white.withValues(alpha: 0.55)
                : AppTheme.glassBorder,
            width: 1,
          ),
          boxShadow: selected
              ? [
                  BoxShadow(
                    color: AppTheme.primary.withValues(alpha: 0.45),
                    blurRadius: 14,
                    offset: const Offset(0, 4),
                  ),
                ]
              : null,
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            if (icon != null) ...[
              Icon(icon, size: 15, color: AppTheme.textPrimary),
              const SizedBox(width: 6),
            ],
            Text(
              label,
              style: TextStyle(
                color: selected ? Colors.white : AppTheme.textSecondary,
                fontSize: 13,
                fontWeight: selected ? FontWeight.w700 : FontWeight.w500,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// Glowing circular play / pause button for list rows and hero banners.
class LiquidGlassPlayButton extends StatelessWidget {
  final VoidCallback? onTap;
  final double size;
  final bool isPlaying;
  final bool filledAccent;

  const LiquidGlassPlayButton({
    super.key,
    required this.onTap,
    this.size = 36,
    this.isPlaying = false,
    this.filledAccent = false,
  });

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onTap,
        customBorder: const CircleBorder(),
        child: Container(
          width: size,
          height: size,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            gradient: filledAccent
                ? AppTheme.primaryGradient
                : LinearGradient(
                    begin: Alignment.topLeft,
                    end: Alignment.bottomRight,
                    colors: [
                      Colors.white.withValues(alpha: 0.34),
                      Colors.white.withValues(alpha: 0.16),
                    ],
                  ),
            border: Border.all(
              color: Colors.white.withValues(alpha: filledAccent ? 0.55 : 0.60),
              width: 1,
            ),
            boxShadow: [
              BoxShadow(
                color: filledAccent
                    ? AppTheme.primary.withValues(alpha: 0.48)
                    : const Color(0x281D1559),
                blurRadius: 12,
                offset: const Offset(0, 4),
              ),
            ],
          ),
          child: Icon(
            isPlaying ? Icons.pause_rounded : Icons.play_arrow_rounded,
            size: size * 0.56,
            color: Colors.white,
          ),
        ),
      ),
    );
  }
}

/// Rounded artwork container that always resolves relative local cover paths via AppConstants.
class CoverArtBox extends StatelessWidget {
  final String? coverUrl;
  final double width;
  final double height;
  final double borderRadius;
  final IconData fallbackIcon;
  final int seedIndex;
  final bool showVipBadge;

  const CoverArtBox({
    super.key,
    required this.coverUrl,
    required this.width,
    required this.height,
    this.borderRadius = 14,
    this.fallbackIcon = Icons.menu_book_rounded,
    this.seedIndex = 0,
    this.showVipBadge = false,
  });

  static const List<List<Color>> _fallbackPalettes = [
    [Color(0xFF8B5CF6), Color(0xFF3B82F6)],
    [Color(0xFFEC4899), Color(0xFF6366F1)],
    [Color(0xFF06B6D4), Color(0xFF6D28D9)],
    [Color(0xFF7C3AED), Color(0xFFF24998)],
  ];

  @override
  Widget build(BuildContext context) {
    final resolved = AppConstants.resolveMediaUrl(coverUrl);
    final radius = BorderRadius.circular(borderRadius);

    return Container(
      width: width,
      height: height,
      decoration: BoxDecoration(
        borderRadius: radius,
        border: Border.all(
          color: Colors.white.withValues(alpha: 0.38),
          width: 1,
        ),
      ),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(borderRadius - 1),
        child: Stack(
          fit: StackFit.expand,
          children: [
            if (resolved != null && resolved.isNotEmpty)
              Image.network(
                resolved,
                fit: BoxFit.cover,
                errorBuilder: (_, __, ___) => _fallback(),
              )
            else
              _fallback(),
            if (showVipBadge)
              Positioned(
                top: 6,
                right: 6,
                child: Container(
                  padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                  decoration: BoxDecoration(
                    gradient: const LinearGradient(
                      colors: [Color(0xFFFBBF24), Color(0xFFF59E0B)],
                    ),
                    borderRadius: BorderRadius.circular(999),
                    boxShadow: const [
                      BoxShadow(
                        color: Color(0x44000000),
                        blurRadius: 6,
                      ),
                    ],
                  ),
                  child: const Text(
                    'VIP',
                    style: TextStyle(
                      color: Color(0xFF231702),
                      fontSize: 9,
                      fontWeight: FontWeight.w900,
                      letterSpacing: 0.4,
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }

  Widget _fallback() {
    final colors = _fallbackPalettes[seedIndex.abs() % _fallbackPalettes.length];
    return DecoratedBox(
      decoration: BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: colors,
        ),
      ),
      child: Center(
        child: Icon(
          fallbackIcon,
          size: (width < height ? width : height) * 0.42,
          color: Colors.white.withValues(alpha: 0.90),
        ),
      ),
    );
  }
}

/// Destination metadata for the 4-tab frosted Liquid Glass bottom dock.
class GlassDockItem {
  final IconData icon;
  final IconData activeIcon;
  final String label;

  const GlassDockItem({
    required this.icon,
    required this.activeIcon,
    required this.label,
  });
}

/// Frosted full-width bottom navigation dock matching the Pinterest LiquidGlass UI.
class LiquidGlassBottomDock extends StatelessWidget {
  final int selectedIndex;
  final ValueChanged<int> onSelected;
  final List<GlassDockItem> items;

  const LiquidGlassBottomDock({
    super.key,
    required this.selectedIndex,
    required this.onSelected,
    required this.items,
  });

  @override
  Widget build(BuildContext context) {
    final bottomPadding = MediaQuery.of(context).padding.bottom;

    return Padding(
      padding: EdgeInsets.fromLTRB(12, 6, 12, bottomPadding > 0 ? bottomPadding : 10),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(28),
        child: BackdropFilter(
          filter: ImageFilter.blur(sigmaX: 24, sigmaY: 24),
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(28),
              gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [
                  Colors.white.withValues(alpha: 0.28),
                  Colors.white.withValues(alpha: 0.14),
                ],
              ),
              border: Border.all(
                color: Colors.white.withValues(alpha: 0.45),
                width: 1,
              ),
              boxShadow: const [
                BoxShadow(
                  color: Color(0x3022186A),
                  blurRadius: 24,
                  offset: Offset(0, 10),
                ),
              ],
            ),
            child: Row(
              children: List.generate(items.length, (idx) {
                final item = items[idx];
                final active = idx == selectedIndex;
                return Expanded(
                  child: GestureDetector(
                    behavior: HitTestBehavior.opaque,
                    onTap: () => onSelected(idx),
                    child: AnimatedContainer(
                      duration: const Duration(milliseconds: 200),
                      curve: Curves.easeOutCubic,
                      margin: const EdgeInsets.symmetric(horizontal: 3),
                      padding: const EdgeInsets.symmetric(vertical: 8),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(20),
                        gradient: active ? AppTheme.primaryGradient : null,
                        border: active
                            ? Border.all(
                                color: Colors.white.withValues(alpha: 0.45),
                                width: 1,
                              )
                            : null,
                        boxShadow: active
                            ? [
                                BoxShadow(
                                  color: AppTheme.primary.withValues(alpha: 0.48),
                                  blurRadius: 14,
                                  offset: const Offset(0, 4),
                                ),
                              ]
                            : null,
                      ),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Icon(
                            active ? item.activeIcon : item.icon,
                            size: 22,
                            color: active
                                ? Colors.white
                                : Colors.white.withValues(alpha: 0.78),
                          ),
                          const SizedBox(height: 3),
                          Text(
                            item.label,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(
                              fontSize: 11,
                              fontWeight:
                                  active ? FontWeight.w700 : FontWeight.w500,
                              color: active
                                  ? Colors.white
                                  : Colors.white.withValues(alpha: 0.78),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                );
              }),
            ),
          ),
        ),
      ),
    );
  }
}

/// Reusable circular category icon button with soft inner glow.
class LiquidCategoryCircle extends StatelessWidget {
  final String label;
  final IconData icon;
  final Color glowColor;
  final bool selected;
  final VoidCallback onTap;

  const LiquidCategoryCircle({
    super.key,
    required this.label,
    required this.icon,
    required this.glowColor,
    required this.onTap,
    this.selected = false,
  });

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: onTap,
      child: SizedBox(
        width: 68,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ClipOval(
              child: BackdropFilter(
                filter: ImageFilter.blur(sigmaX: 16, sigmaY: 16),
                child: AnimatedContainer(
                  duration: const Duration(milliseconds: 180),
                  width: 58,
                  height: 58,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    gradient: RadialGradient(
                      center: const Alignment(-0.25, -0.35),
                      radius: 0.9,
                      colors: [
                        glowColor.withValues(alpha: selected ? 0.85 : 0.56),
                        Colors.white.withValues(alpha: selected ? 0.28 : 0.14),
                      ],
                    ),
                    border: Border.all(
                      color: Colors.white.withValues(alpha: selected ? 0.90 : 0.52),
                      width: selected ? 1.6 : 1,
                    ),
                    boxShadow: [
                      BoxShadow(
                        color: glowColor.withValues(alpha: selected ? 0.55 : 0.30),
                        blurRadius: 16,
                        offset: const Offset(0, 6),
                      ),
                    ],
                  ),
                  child: Icon(icon, color: Colors.white, size: 24),
                ),
              ),
            ),
            const SizedBox(height: 7),
            Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                color: selected ? Colors.white : AppTheme.textSecondary,
                fontSize: 12,
                fontWeight: selected ? FontWeight.w700 : FontWeight.w500,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// Consistent VIP pill badge.
class LiquidVipBadge extends StatelessWidget {
  final String label;
  final bool locked;

  const LiquidVipBadge({
    super.key,
    this.label = 'VIP',
    this.locked = false,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
      decoration: BoxDecoration(
        gradient: LinearGradient(
          colors: locked
              ? [
                  AppTheme.vipGold.withValues(alpha: 0.35),
                  const Color(0xFFF59E0B).withValues(alpha: 0.22),
                ]
              : [
                  const Color(0xFFFDE68A).withValues(alpha: 0.30),
                  AppTheme.vipGold.withValues(alpha: 0.22),
                ],
        ),
        borderRadius: BorderRadius.circular(999),
        border: Border.all(
          color: AppTheme.vipGold.withValues(alpha: 0.65),
          width: 1,
        ),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(
            locked ? Icons.lock_rounded : Icons.workspace_premium_rounded,
            size: 11,
            color: const Color(0xFFFDE68A),
          ),
          const SizedBox(width: 3),
          Text(
            label,
            style: const TextStyle(
              color: Color(0xFFFDE68A),
              fontSize: 10,
              fontWeight: FontWeight.w800,
              letterSpacing: 0.4,
            ),
          ),
        ],
      ),
    );
  }
}

/// Verified-style blue star badge shown next to VIP users' names and avatars.
class LiquidVipStarMark extends StatelessWidget {
  final double size;
  final String tooltip;

  const LiquidVipStarMark({
    super.key,
    this.size = 20,
    this.tooltip = 'VIP Member',
  });

  @override
  Widget build(BuildContext context) {
    return Tooltip(
      message: tooltip,
      child: SizedBox(
        width: size,
        height: size,
        child: Stack(
          alignment: Alignment.center,
          children: [
            CustomPaint(
              size: Size.square(size),
              painter: const _BlueSealPainter(),
            ),
            Icon(
              Icons.star_rounded,
              size: size * 0.58,
              color: Colors.white,
            ),
          ],
        ),
      ),
    );
  }
}

class _BlueSealPainter extends CustomPainter {
  const _BlueSealPainter();

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);
    final outerRadius = size.width / 2;
    final innerRadius = outerRadius * 0.80;
    const lobes = 10;

    final path = Path();
    for (int i = 0; i < lobes * 2; i++) {
      final angle = (math.pi / lobes) * i - math.pi / 2;
      final r = i.isEven ? outerRadius : innerRadius;
      final x = center.dx + r * math.cos(angle);
      final y = center.dy + r * math.sin(angle);
      if (i == 0) {
        path.moveTo(x, y);
      } else {
        path.lineTo(x, y);
      }
    }
    path.close();

    // Soft verified blue glow
    canvas.drawPath(
      path,
      Paint()
        ..color = const Color(0xFF289BFF).withValues(alpha: 0.45)
        ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 4),
    );

    // Rich verified blue fill gradient
    canvas.drawPath(
      path,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Color(0xFF47B3FF), Color(0xFF1D74FF)],
        ).createShader(Rect.fromCircle(center: center, radius: outerRadius)),
    );

    // Subtle specular ring edge
    canvas.drawPath(
      path,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 0.8
        ..color = Colors.white.withValues(alpha: 0.72),
    );
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) => false;
}

/// Circular user avatar that resolves backend avatar URLs and falls back to initial gradient.
class UserAvatarCircle extends StatelessWidget {
  final UserProfile? user;
  final double size;
  final bool showVipStar;
  final VoidCallback? onTap;

  const UserAvatarCircle({
    super.key,
    required this.user,
    this.size = 42,
    this.showVipStar = true,
    this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final resolved = AppConstants.resolveMediaUrl(user?.avatarUrl);
    final rawName = user?.displayName.trim() ?? '';
    final initial = rawName.isNotEmpty ? rawName[0].toUpperCase() : 'U';
    final isVip = showVipStar && (user?.vipActive ?? false);

    final avatar = SizedBox(
      width: size,
      height: size,
      child: Stack(
        clipBehavior: Clip.none,
        children: [
          Container(
            width: size,
            height: size,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              gradient: AppTheme.pinkGlowGradient,
              border: Border.all(
                color: isVip
                    ? const Color(0xFF7FD0FF)
                    : Colors.white.withValues(alpha: 0.75),
                width: size >= 70 ? 2.4 : 1.5,
              ),
              boxShadow: [
                BoxShadow(
                  color: (isVip
                          ? const Color(0xFF289BFF)
                          : AppTheme.accentPink)
                      .withValues(alpha: 0.40),
                  blurRadius: size >= 70 ? 20 : 12,
                ),
              ],
            ),
            child: ClipOval(
              child: resolved != null && resolved.isNotEmpty
                  ? Image.network(
                      resolved,
                      width: size,
                      height: size,
                      fit: BoxFit.cover,
                      errorBuilder: (_, __, ___) => _initialFallback(initial),
                    )
                  : _initialFallback(initial),
            ),
          ),
          if (isVip)
            Positioned(
              right: -2,
              bottom: -2,
              child: LiquidVipStarMark(
                size: (size * 0.40).clamp(16.0, 30.0),
              ),
            ),
        ],
      ),
    );

    if (onTap == null) return avatar;
    return GestureDetector(onTap: onTap, child: avatar);
  }

  Widget _initialFallback(String initial) => Center(
        child: Text(
          initial,
          style: TextStyle(
            fontWeight: FontWeight.w800,
            fontSize: size * 0.39,
            color: Colors.white,
          ),
        ),
      );
}

/// Reusable Aurelia glass-book brand mark image with specular border and glow.
class AureliaLogoMark extends StatelessWidget {
  final double size;
  final double borderRadius;

  const AureliaLogoMark({
    super.key,
    this.size = 36,
    this.borderRadius = 11,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(borderRadius),
        border: Border.all(
          color: const Color(0xCCFFE6A3),
          width: size >= 70 ? 1.5 : 1.0,
        ),
        boxShadow: [
          BoxShadow(
            color: const Color(0xFFFFD166).withValues(alpha: 0.28),
            blurRadius: size >= 70 ? 28 : 12,
            offset: Offset(0, size >= 70 ? 10 : 4),
          ),
          BoxShadow(
            color: AppTheme.primary.withValues(alpha: 0.38),
            blurRadius: size >= 70 ? 22 : 10,
          ),
        ],
      ),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(borderRadius - 1),
        child: Image.asset(
          'assets/images/aurelia_logo.png',
          width: size,
          height: size,
          fit: BoxFit.cover,
        ),
      ),
    );
  }
}

/// Frosted status pill showing whether an audiobook is Releasing (ONGOING), Finished (COMPLETED), or Hiatus (HIATUS).
class LiquidReleaseStatusBadge extends StatelessWidget {
  final String releaseStatus;
  final bool compact;

  const LiquidReleaseStatusBadge({
    super.key,
    required this.releaseStatus,
    this.compact = false,
  });

  @override
  Widget build(BuildContext context) {
    final normalized = releaseStatus.toUpperCase();
    final (String label, IconData icon, Color bg, Color border, Color fg) =
        switch (normalized) {
      'COMPLETED' => (
          'Finished',
          Icons.check_circle_rounded,
          const Color(0x389B87FF),
          const Color(0x99C4B5FD),
          const Color(0xFFEDE9FE),
        ),
      'HIATUS' => (
          'Hiatus',
          Icons.pause_circle_rounded,
          const Color(0x3BF59E0B),
          const Color(0x99FBBF24),
          const Color(0xFFFEF3C7),
        ),
      _ => (
          'Releasing',
          Icons.podcasts_rounded,
          const Color(0x3B10B981),
          const Color(0x9934D399),
          const Color(0xFFD1FAE5),
        ),
    };

    return Container(
      padding: EdgeInsets.symmetric(
        horizontal: compact ? 6.5 : 8.5,
        vertical: compact ? 2 : 3.5,
      ),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(999),
        border: Border.all(color: border, width: 1),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: compact ? 10 : 12, color: fg),
          const SizedBox(width: 3.5),
          Text(
            label,
            style: TextStyle(
              color: fg,
              fontSize: compact ? 9.5 : 10.5,
              fontWeight: FontWeight.w800,
              letterSpacing: 0.2,
            ),
          ),
        ],
      ),
    );
  }
}

/// Frosted pill tag showing how many episodes are already released, matching LiquidReleaseStatusBadge.
class LiquidEpisodeCountBadge extends StatelessWidget {
  final int count;
  final bool compact;
  final bool includeReleased;

  const LiquidEpisodeCountBadge({
    super.key,
    required this.count,
    this.compact = false,
    this.includeReleased = false,
  });

  @override
  Widget build(BuildContext context) {
    final unit = count == 1 ? 'Episode' : 'Episodes';
    final label = includeReleased ? '$count $unit Released' : '$count $unit';

    return Container(
      padding: EdgeInsets.symmetric(
        horizontal: compact ? 6.5 : 8.5,
        vertical: compact ? 2 : 3.5,
      ),
      decoration: BoxDecoration(
        color: const Color(0x2EFFFFFF),
        borderRadius: BorderRadius.circular(999),
        border: Border.all(
          color: const Color(0x6BFFFFFF),
          width: 1,
        ),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(
            Icons.headphones_rounded,
            size: compact ? 10 : 12,
            color: Colors.white,
          ),
          const SizedBox(width: 3.5),
          Text(
            label,
            style: TextStyle(
              color: Colors.white,
              fontSize: compact ? 9.5 : 10.5,
              fontWeight: FontWeight.w800,
              letterSpacing: 0.2,
            ),
          ),
        ],
      ),
    );
  }
}
