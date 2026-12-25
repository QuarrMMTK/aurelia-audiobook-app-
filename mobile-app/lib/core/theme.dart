import 'package:flutter/material.dart';

class AppTheme {
  AppTheme._();

  // Ambient Liquid Glass palette inspired by luminous lavender/violet/magenta glassmorphism
  static const Color bgTop = Color(0xFF9EA8F5);
  static const Color bgMid = Color(0xFF6B6CD8);
  static const Color bgDeep = Color(0xFF4F5FD4);
  static const Color bgBottom = Color(0xFF8DA2F2);

  static const Color background = Color(0xFF6B6CD8);
  static const Color surface = Color(0xFF5D63C9);
  static const Color surfaceElevated = Color(0xFF7076DC);

  // Glass layers
  static const Color glassFillStrong = Color(0x3DFFFFFF); // ~24% white
  static const Color glassFill = Color(0x2BFFFFFF); // ~17% white
  static const Color glassFillSoft = Color(0x1EFFFFFF); // ~12% white
  static const Color glassBorder = Color(0x6EFFFFFF); // ~43% specular white
  static const Color glassBorderStrong = Color(0x99FFFFFF); // ~60% white
  static const Color glassShadow = Color(0x29251D6E);

  // Accents
  static const Color primary = Color(0xFF7B5CFF);
  static const Color primaryDeep = Color(0xFF5A45EE);
  static const Color primarySoft = Color(0xFFA78BFA);
  static const Color accentPink = Color(0xFFF24998);
  static const Color accentCyan = Color(0xFF4FA8FF);
  static const Color vipGold = Color(0xFFFBBF24);

  // Typography
  static const Color textPrimary = Color(0xFFFFFFFF);
  static const Color textSecondary = Color(0xD6FFFFFF); // ~84% white
  static const Color textMuted = Color(0xB3FFFFFF); // ~70% white

  static const LinearGradient primaryGradient = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [Color(0xFF8B6BFF), Color(0xFF5F48F2)],
  );

  static const LinearGradient pinkGlowGradient = LinearGradient(
    begin: Alignment.centerLeft,
    end: Alignment.centerRight,
    colors: [Color(0xFFCE59FF), accentPink],
  );

  static const LinearGradient playerButtonGradient = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [Color(0xFFFFFFFF), Color(0xFFE7E3FF)],
  );

  static const LinearGradient sheetGradient = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [Color(0xFF7B7FE4), Color(0xFF5458C2)],
  );

  static ThemeData get darkTheme {
    final scheme = ColorScheme.fromSeed(
      seedColor: primary,
      brightness: Brightness.dark,
      surface: surface,
    ).copyWith(
      primary: const Color(0xFFC4B5FD),
      secondary: accentPink,
      surface: surface,
      onSurface: textPrimary,
      onPrimary: const Color(0xFF281D6B),
    );

    return ThemeData(
      useMaterial3: true,
      colorScheme: scheme,
      scaffoldBackgroundColor: bgDeep,
      textTheme: const TextTheme(
        headlineMedium: TextStyle(
          color: textPrimary,
          fontWeight: FontWeight.w800,
          letterSpacing: -0.4,
        ),
        titleLarge: TextStyle(
          color: textPrimary,
          fontWeight: FontWeight.w700,
          letterSpacing: -0.2,
        ),
        titleMedium: TextStyle(
          color: textPrimary,
          fontWeight: FontWeight.w600,
        ),
        bodyMedium: TextStyle(color: textPrimary),
        bodySmall: TextStyle(color: textMuted),
      ),
      appBarTheme: const AppBarTheme(
        backgroundColor: Colors.transparent,
        foregroundColor: textPrimary,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: const Color(0xFF5B5FC9),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(24),
          side: const BorderSide(color: glassBorder, width: 1),
        ),
      ),
      bottomSheetTheme: const BottomSheetThemeData(
        backgroundColor: Color(0xFF5B5FC9),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        ),
      ),
      snackBarTheme: SnackBarThemeData(
        backgroundColor: const Color(0xE63D368E),
        contentTextStyle: const TextStyle(
          color: textPrimary,
          fontWeight: FontWeight.w500,
        ),
        behavior: SnackBarBehavior.floating,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(16),
          side: const BorderSide(color: glassBorder),
        ),
      ),
      cardTheme: CardThemeData(
        color: glassFill,
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(20),
          side: const BorderSide(color: glassBorder, width: 1),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: glassFillSoft,
        hintStyle: const TextStyle(color: textMuted),
        labelStyle: const TextStyle(color: textSecondary),
        prefixIconColor: textSecondary,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(16),
          borderSide: const BorderSide(color: glassBorder, width: 1),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(16),
          borderSide: const BorderSide(color: glassBorder, width: 1),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(16),
          borderSide: const BorderSide(color: glassBorderStrong, width: 1.4),
        ),
        errorBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(16),
          borderSide: const BorderSide(color: Color(0xFFFF85A1), width: 1.2),
        ),
        contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
      ),
      elevatedButtonTheme: ElevatedButtonThemeData(
        style: ElevatedButton.styleFrom(
          backgroundColor: primary,
          foregroundColor: textPrimary,
          elevation: 0,
          padding: const EdgeInsets.symmetric(horizontal: 22, vertical: 14),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
          textStyle: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
        ),
      ),
      textButtonTheme: TextButtonThemeData(
        style: TextButton.styleFrom(
          foregroundColor: textPrimary,
          textStyle: const TextStyle(fontWeight: FontWeight.w600),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: textPrimary,
          side: const BorderSide(color: glassBorder),
          backgroundColor: glassFillSoft,
          padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 12),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
          textStyle: const TextStyle(fontWeight: FontWeight.w600),
        ),
      ),
      progressIndicatorTheme: const ProgressIndicatorThemeData(
        color: textPrimary,
        linearTrackColor: Color(0x33FFFFFF),
      ),
      dividerTheme: const DividerThemeData(
        color: Color(0x2EFFFFFF),
        thickness: 1,
      ),
    );
  }
}
