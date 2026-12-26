import 'dart:io';
import 'dart:ui';

import 'package:flutter/material.dart';

import 'tokens.dart';

/// 磨砂玻璃只在这里实现。别处不直接写 BackdropFilter。
///
/// 系统开了高对比度，或者设置里选了纯色，就换成实色。
class QfliGlass extends StatelessWidget {
  static bool isEnabledByDefaultOn(String operatingSystem) {
    final name = operatingSystem.toLowerCase();
    return name != 'ohos' && name != 'harmonyos';
  }

  static bool get defaultEnabled =>
      isEnabledByDefaultOn(Platform.operatingSystem);

  const QfliGlass({
    required this.child,
    required this.tint,
    required this.flat,
    this.corners = BorderRadius.zero,
    this.grouped = false,
    this.enabled = true,
    this.edge = true,
    super.key,
  });

  final Widget child;
  final Color tint;
  final Color flat;
  final BorderRadius corners;

  /// 同屏几块玻璃共用一次背景复制，外面要有 BackdropGroup。
  final bool grouped;

  /// 弹层盖住时先关掉底下的模糊。
  final bool enabled;
  final bool edge;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final glass = t.glass && !MediaQuery.highContrastOf(context);
    final body = DecoratedBox(
      decoration: BoxDecoration(
        color: glass ? tint : flat,
        border: edge && glass
            ? Border(top: BorderSide(color: t.line, width: .75))
            : null,
      ),
      child: child,
    );
    if (!glass) return ClipRRect(borderRadius: corners, child: body);
    final filter = ImageFilter.blur(
      sigmaX: QfliTokens.blurSigma,
      sigmaY: QfliTokens.blurSigma,
      tileMode: TileMode.mirror,
    );
    return ClipRRect(
      borderRadius: corners,
      child: grouped
          ? BackdropFilter.grouped(
              filter: filter,
              enabled: enabled,
              child: body,
            )
          : BackdropFilter(filter: filter, enabled: enabled, child: body),
    );
  }
}
