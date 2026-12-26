import 'package:flutter/material.dart';

/// 设计数值只写在这里。两套界面共用一份，圆角只有 [radius] 一个数。
@immutable
class QfliTokens extends ThemeExtension<QfliTokens> {
  const QfliTokens({
    required this.radius,
    required this.glass,
    required this.brand,
    required this.onBrand,
    required this.tonal,
    required this.onTonal,
    required this.indicator,
    required this.bg,
    required this.card,
    required this.sunk,
    required this.container,
    required this.sheetList,
    required this.ink,
    required this.mute,
    required this.line,
    required this.outline,
    required this.track,
    required this.running,
    required this.wait,
    required this.waitFill,
    required this.error,
    required this.errorFill,
    required this.barTint,
    required this.sheetTint,
    required this.preview,
  });

  /// 用户要「弧度保持一致、不要太大」。改这一个数，全部跟着变。
  static const double defaultRadius = 8;

  static const double blurSigma = 24;

  final double radius;
  final bool glass;
  final Color brand;
  final Color onBrand;
  final Color tonal;
  final Color onTonal;
  final Color indicator;
  final Color bg;
  final Color card;
  final Color sunk;
  final Color container;
  final Color sheetList;
  final Color ink;
  final Color mute;
  final Color line;
  final Color outline;
  final Color track;
  final Color running;
  final Color wait;
  final Color waitFill;
  final Color error;
  final Color errorFill;
  final Color barTint;
  final Color sheetTint;
  final Color preview;

  BorderRadius get corners => BorderRadius.circular(radius);

  BorderRadius get topCorners =>
      BorderRadius.vertical(top: Radius.circular(radius));

  OutlinedBorder get shape => RoundedRectangleBorder(borderRadius: corners);

  static QfliTokens of(BuildContext context) =>
      Theme.of(context).extension<QfliTokens>()!;

  factory QfliTokens.light({
    double radius = defaultRadius,
    bool glass = true,
  }) => QfliTokens(
    radius: radius,
    glass: glass,
    brand: const Color(0xFF1FCBA1),
    onBrand: const Color(0xFF04261D),
    tonal: const Color(0xFFC9F5E8),
    onTonal: const Color(0xFF003F30),
    indicator: const Color(0xFFAEEEDB),
    bg: const Color(0xFFEFF5F3),
    card: const Color(0xFFFFFFFF),
    sunk: const Color(0xFFEEF3F2),
    container: const Color(0xFFE0E9E6),
    sheetList: const Color(0xFFFFFFFF),
    ink: const Color(0xFF0E1B2C),
    mute: const Color(0xFF4F5D69),
    line: const Color(0x140E1B2C),
    outline: const Color(0x330E1B2C),
    track: const Color(0x1F0E1B2C),
    running: const Color(0xFF00755A),
    wait: const Color(0xFFA35200),
    waitFill: const Color(0xFFFFA928),
    error: const Color(0xFFC5303A),
    errorFill: const Color(0xFFFF5F66),
    barTint: const Color(0xE8EFF5F3),
    sheetTint: const Color(0xEDEFF5F3),
    preview: const Color(0xFFBDEEDF),
  );

  factory QfliTokens.dark({
    double radius = defaultRadius,
    bool glass = true,
  }) => QfliTokens(
    radius: radius,
    glass: glass,
    brand: const Color(0xFF1FCBA1),
    onBrand: const Color(0xFF04261D),
    tonal: const Color(0xFF0F3F35),
    onTonal: const Color(0xFF9DF3DA),
    indicator: const Color(0xFF14594A),
    bg: const Color(0xFF0D131A),
    card: const Color(0xFF18202A),
    sunk: const Color(0xFF1F2934),
    container: const Color(0xFF222D38),
    sheetList: const Color(0xFF1F2934),
    ink: const Color(0xFFE9EFF4),
    mute: const Color(0xFFA0ADBA),
    line: const Color(0x14FFFFFF),
    outline: const Color(0x38FFFFFF),
    track: const Color(0x24FFFFFF),
    running: const Color(0xFF4FDFBA),
    wait: const Color(0xFFFFBD59),
    waitFill: const Color(0xFFFFA928),
    error: const Color(0xFFFF8A8E),
    errorFill: const Color(0xFFFF5F66),
    barTint: const Color(0xE6141C25),
    sheetTint: const Color(0xED0D131A),
    preview: const Color(0xFF17493E),
  );

  @override
  QfliTokens copyWith() => this;

  @override
  QfliTokens lerp(covariant QfliTokens? other, double t) =>
      other == null || t < .5 ? this : other;
}

/// 西文和数字用 Google Sans Flex，中文用系统自带的。
TextStyle qfliText(
  double size,
  double weight, {
  double? height,
  Color? color,
  bool tabular = false,
  bool mono = false,
}) => TextStyle(
  fontFamily: mono ? 'RM' : 'GSF',
  fontFamilyFallback: const ['PingFang SC', 'HarmonyOS Sans SC', 'Noto Sans SC'],
  fontSize: size,
  fontWeight: FontWeight.values[(weight / 100).round().clamp(1, 9) - 1],
  fontVariations: [FontVariation('wght', weight)],
  fontFeatures: tabular ? const [FontFeature.tabularFigures()] : null,
  height: height,
  leadingDistribution: TextLeadingDistribution.even,
  color: color,
);

ThemeData qfliTheme(Brightness brightness, {double? radius, bool glass = true}) {
  final r = radius ?? QfliTokens.defaultRadius;
  final dark = brightness == Brightness.dark;
  final t = dark
      ? QfliTokens.dark(radius: r, glass: glass)
      : QfliTokens.light(radius: r, glass: glass);
  final scheme = ColorScheme(
    brightness: brightness,
    primary: t.brand,
    onPrimary: t.onBrand,
    secondary: t.running,
    onSecondary: t.bg,
    secondaryContainer: t.tonal,
    onSecondaryContainer: t.onTonal,
    error: t.error,
    onError: t.bg,
    surface: t.bg,
    onSurface: t.ink,
    onSurfaceVariant: t.mute,
    surfaceContainerLowest: t.card,
    surfaceContainerLow: t.card,
    surfaceContainer: t.sunk,
    surfaceContainerHigh: t.container,
    surfaceContainerHighest: t.container,
    outline: t.outline,
    outlineVariant: t.line,
    surfaceTint: Colors.transparent,
    shadow: Colors.black,
  );
  final button = ButtonStyle(
    shape: WidgetStatePropertyAll(t.shape),
    minimumSize: const WidgetStatePropertyAll(Size(48, 48)),
    padding: const WidgetStatePropertyAll(EdgeInsets.symmetric(horizontal: 16)),
    textStyle: WidgetStatePropertyAll(qfliText(16, 600)),
    elevation: const WidgetStatePropertyAll(0),
  );
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: t.bg,
    splashFactory: InkRipple.splashFactory,
    splashColor: t.ink.withAlpha(20),
    highlightColor: t.ink.withAlpha(15),
    fontFamily: 'GSF',
    extensions: [t],
    filledButtonTheme: FilledButtonThemeData(style: button),
    iconButtonTheme: IconButtonThemeData(
      style: ButtonStyle(
        shape: WidgetStatePropertyAll(t.shape),
        minimumSize: const WidgetStatePropertyAll(Size(48, 48)),
      ),
    ),
    segmentedButtonTheme: SegmentedButtonThemeData(
      style: ButtonStyle(
        shape: WidgetStatePropertyAll(t.shape),
        side: WidgetStatePropertyAll(BorderSide(color: t.outline)),
        minimumSize: const WidgetStatePropertyAll(Size(44, 44)),
        textStyle: WidgetStatePropertyAll(qfliText(14, 600)),
      ),
    ),
    chipTheme: ChipThemeData(
      shape: t.shape,
      side: WidgetStateBorderSide.resolveWith(
        (s) => BorderSide(
          color: s.contains(WidgetState.selected)
              ? Colors.transparent
              : t.outline,
        ),
      ),
      backgroundColor: Colors.transparent,
      selectedColor: t.tonal,
      checkmarkColor: t.onTonal,
      labelStyle: qfliText(14, 550, color: t.mute),
      secondaryLabelStyle: qfliText(14, 550, color: t.onTonal),
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 7),
    ),
    navigationBarTheme: NavigationBarThemeData(
      height: 64,
      elevation: 0,
      backgroundColor: Colors.transparent,
      surfaceTintColor: Colors.transparent,
      shadowColor: Colors.transparent,
      indicatorColor: t.indicator,
      indicatorShape: t.shape,
      labelTextStyle: WidgetStateProperty.resolveWith(
        (s) => qfliText(
          12,
          600,
          height: 16 / 12,
          color: s.contains(WidgetState.selected) ? t.ink : t.mute,
        ),
      ),
      iconTheme: WidgetStateProperty.resolveWith(
        (s) => IconThemeData(
          size: 24,
          color: s.contains(WidgetState.selected) ? t.onTonal : t.mute,
        ),
      ),
    ),
    floatingActionButtonTheme: FloatingActionButtonThemeData(
      backgroundColor: t.brand,
      foregroundColor: t.onBrand,
      shape: t.shape,
      elevation: 2,
      focusElevation: 2,
      hoverElevation: 2,
      highlightElevation: 2,
      extendedSizeConstraints: const BoxConstraints.tightFor(height: 56),
      extendedIconLabelSpacing: 10,
      extendedPadding: const EdgeInsetsDirectional.only(start: 16, end: 20),
      extendedTextStyle: qfliText(16, 600),
    ),
    snackBarTheme: SnackBarThemeData(
      behavior: SnackBarBehavior.floating,
      shape: t.shape,
      backgroundColor: t.ink,
      contentTextStyle: qfliText(15, 500, color: t.bg),
      elevation: 0,
    ),
    progressIndicatorTheme: ProgressIndicatorThemeData(color: t.running),
  );
}
