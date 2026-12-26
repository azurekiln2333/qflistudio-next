import Flutter
import UIKit

/// 「无障碍能力」通道 `qflistudio/accessibility` 的 iOS 实现。
///
/// 与 Dart 侧 `qfli_glass_preference.dart` 的契约逐字对齐：
///   - `getReduceTransparency`：系统「降低透明度」开关，读
///     `UIAccessibility.isReduceTransparencyEnabled`，玻璃据此退回纯色。
///   - `getSdkInt`：只在 Android 有意义，iOS 不支持，回
///     `FlutterMethodNotImplemented`；Dart 侧按 null（可模糊）回退。
///
/// 来源真实性：`UIAccessibility.isReduceTransparencyEnabled` 是系统真实
/// 开关，iOS 8 起可用。测试注入读数闭包验证判定与契约，不冒充系统状态。
///
/// 引擎生命周期：由 AppDelegate 在 `didInitializeImplicitFlutterEngine`
/// 里装配；引擎重建会重调该方法并新建桥，旧桥随旧 messenger 失效。
final class AccessibilityBridge {
  static let channelName = "qflistudio/accessibility"

  /// 读系统「降低透明度」的最小接口，测试里注入假实现。
  private let isReduceTransparencyEnabled: () -> Bool

  /// 生产构造：读真实系统开关。
  convenience init() {
    self.init(isReduceTransparencyEnabled: { UIAccessibility.isReduceTransparencyEnabled })
  }

  /// 测试构造：注入读数闭包。
  init(isReduceTransparencyEnabled: @escaping () -> Bool) {
    self.isReduceTransparencyEnabled = isReduceTransparencyEnabled
  }

  /// 读一次系统开关。通道 handler 与测试共用这一条读数路径。
  func readReduceTransparency() -> Bool {
    isReduceTransparencyEnabled()
  }

  /// 通道调用的统一判定。装配的 handler 与测试都走这一条，不重复实现。
  func handle(_ call: FlutterMethodCall, reply: @escaping FlutterResult) {
    switch call.method {
    case "getReduceTransparency":
      reply(readReduceTransparency())
    default:
      // getSdkInt 与未知方法：iOS 不支持，回 notImplemented，Dart 回安全值。
      reply(FlutterMethodNotImplemented)
    }
  }

  /// 把通道装到 messenger 上。
  func install(on messenger: FlutterBinaryMessenger) {
    let channel = FlutterMethodChannel(name: Self.channelName, binaryMessenger: messenger)
    channel.setMethodCallHandler { [handle] call, reply in
      handle(call, reply)
    }
  }
}
