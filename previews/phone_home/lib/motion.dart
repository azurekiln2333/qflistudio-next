import 'package:flutter/material.dart';

/// 动效时长只写在这里，design.md「动效」表。别处不写毫秒数。
abstract final class QfliMotion {
  /// 按下、减弱动态效果时的淡入淡出。
  static const Duration tap = Duration(milliseconds: 100);

  /// 同一块地方换内容。
  static const Duration swap = Duration(milliseconds: 120);

  /// 离开、收起。
  static const Duration exit = Duration(milliseconds: 200);

  /// 进来、展开、挪位置。
  static const Duration enter = Duration(milliseconds: 280);

  /// 卡片展开成一页。
  static const Duration page = Duration(milliseconds: 320);

  /// 单程 800 毫秒，往返一次 1.6 秒。
  static const Duration halfPulse = Duration(milliseconds: 800);

  /// 挪位置、换内容。
  static const Curve move = Easing.standard;

  /// 进来。
  static const Curve comeIn = Easing.emphasizedDecelerate;

  /// 离开。
  static const Curve goOut = Easing.emphasizedAccelerate;

  /// 系统开了「减弱动态效果」。开了就不挪、不闪，只淡入淡出或直接换。
  static bool reduced(BuildContext context) =>
      MediaQuery.disableAnimationsOf(context);

  /// 减弱时返回 [Duration.zero]，画面直接换。
  static Duration whenMotion(BuildContext context, Duration duration) =>
      reduced(context) ? Duration.zero : duration;
}
