import Flutter
import XCTest

@testable import Runner

/// AccessibilityBridge 的单元测试。
///
/// 真实系统开关 `UIAccessibility.isReduceTransparencyEnabled` 经注入闭包走
/// 同一条判定路径；测试注入假值验证判定逻辑与契约，不冒充系统状态。
/// 通道 handler 与测试共用 `handle(_:reply:)`，覆盖装配后的回应与未知方法。
/// 不 mock FlutterBinaryMessenger（协议签名随 Flutter 版本变，CI 才验证装配）。
/// 与 Dart 侧 `qfli_glass_preference.dart` 的契约逐字对齐。
final class AccessibilityBridgeTests: XCTestCase {

  private final class ResultCapture {
    var value: Any?
    var notImplemented = false
  }

  private func capture() -> (FlutterResult, ResultCapture) {
    let box = ResultCapture()
    let result: FlutterResult = { value in
      if let object = value as? NSObject, object == FlutterMethodNotImplemented {
        box.notImplemented = true
      } else {
        box.value = value
      }
    }
    return (result, box)
  }

  private func dispatch(
    _ bridge: AccessibilityBridge,
    _ method: String
  ) -> ResultCapture {
    let (result, box) = capture()
    bridge.handle(FlutterMethodCall(methodName: method, arguments: nil), reply: result)
    return box
  }

  // --- 通道契约 ---

  func testChannelNameMatchesTheDartContract() {
    XCTAssertEqual("qflistudio/accessibility", AccessibilityBridge.channelName)
  }

  // --- 判定逻辑：与通道 handler 走同一读数闭包 ---

  func testReduceTransparencyReadsTheInjectedValue() {
    XCTAssertTrue(AccessibilityBridge(isReduceTransparencyEnabled: { true }).readReduceTransparency())
    XCTAssertFalse(AccessibilityBridge(isReduceTransparencyEnabled: { false }).readReduceTransparency())
  }

  // --- 装配后的 handler 回应（经 handle 直调，与通道 handler 同一实现） ---

  func testHandlerAnswersGetReduceTransparency() {
    let enabled = AccessibilityBridge(isReduceTransparencyEnabled: { true })
    let disabled = AccessibilityBridge(isReduceTransparencyEnabled: { false })
    XCTAssertEqual(true, dispatch(enabled, "getReduceTransparency").value as? Bool)
    XCTAssertEqual(false, dispatch(disabled, "getReduceTransparency").value as? Bool)
    XCTAssertFalse(dispatch(enabled, "getReduceTransparency").notImplemented)
  }

  func testHandlerAnswersNotImplementedForGetSdkInt() {
    let bridge = AccessibilityBridge(isReduceTransparencyEnabled: { true })
    let box = dispatch(bridge, "getSdkInt")
    XCTAssertTrue(box.notImplemented)
    XCTAssertNil(box.value)
  }

  func testHandlerAnswersNotImplementedForUnknownMethods() {
    let bridge = AccessibilityBridge(isReduceTransparencyEnabled: { true })
    let box = dispatch(bridge, "getSomethingElse")
    XCTAssertTrue(box.notImplemented)
    XCTAssertNil(box.value)
  }

  // --- 生命周期：引擎重建新建桥，互不串话 ---

  func testEngineRebuildCreatesIndependentBridges() {
    // 引擎重建会重跑装配并新建桥；两个桥各自独立判定，互不覆盖。
    let enabled = AccessibilityBridge(isReduceTransparencyEnabled: { true })
    let disabled = AccessibilityBridge(isReduceTransparencyEnabled: { false })
    XCTAssertTrue(enabled !== disabled)
    XCTAssertEqual(true, dispatch(enabled, "getReduceTransparency").value as? Bool)
    XCTAssertEqual(false, dispatch(disabled, "getReduceTransparency").value as? Bool)
  }
}
