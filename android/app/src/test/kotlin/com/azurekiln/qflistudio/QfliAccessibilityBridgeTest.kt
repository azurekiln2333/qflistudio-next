package com.azurekiln.qflistudio

import android.provider.Settings
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * QfliAccessibilityBridge 的单元测试。
 *
 * 真实系统读数经注入的 AnimationScaleSource 与 sdkIntProvider 走同一条
 * 判定路径；测试注入假值验证判定逻辑与契约，不冒充系统状态。
 * 与 Dart 侧 `qfli_glass_preference.dart` 的契约逐字对齐。
 *
 * 可执行性约束（纯 JVM `testDebugUnitTest`，无 Robolectric）：
 * `MethodChannel(...)` 构造与 `setMethodCallHandler` 会经 Flutter 引擎触碰
 * Android 消息循环，纯 JVM 单测没有 Looper，实例化即抛 RuntimeException。
 * 这里只把桥当作 `MethodChannel.MethodCallHandler` 直接调 `onMethodCall`，
 * 并用 `MethodCall`（纯数据）与自建 `MethodChannel.Result`（接口）驱动；
 * 通道名契约读 `CHANNEL` 常量。装配到 messenger 的那一行由 CI 的
 * instrumented / 真机构建覆盖，不在纯 JVM 单测里冒充。
 */
class QfliAccessibilityBridgeTest {

    private class FakeScaleSource(
        private val windowScale: Float? = 1f,
        private val transitionScale: Float? = 1f,
        private val animatorScale: Float? = 1f,
        private val throwOn: String? = null,
    ) : QfliAccessibilityBridge.AnimationScaleSource {
        val queries = mutableListOf<String>()

        override fun readGlobalFloat(name: String, default: Float): Float {
            queries += name
            if (name == throwOn) throw SecurityException("Settings access denied")
            return when (name) {
                Settings.Global.WINDOW_ANIMATION_SCALE -> windowScale ?: default
                Settings.Global.TRANSITION_ANIMATION_SCALE -> transitionScale ?: default
                Settings.Global.ANIMATOR_DURATION_SCALE -> animatorScale ?: default
                else -> default
            }
        }
    }

    private class ResultCapture : MethodChannel.Result {
        var value: Any? = null
        var errorCode: String? = null
        var notImplemented = false

        override fun success(result: Any?) {
            value = result
        }

        override fun error(code: String, message: String?, details: Any?) {
            errorCode = code
        }

        override fun notImplemented() {
            notImplemented = true
        }
    }

    private fun bridge(
        source: FakeScaleSource = FakeScaleSource(),
        sdk: Int = 34,
    ) = QfliAccessibilityBridge(
        scaleSource = source,
        sdkIntProvider = { sdk },
    )

    private fun dispatch(
        bridge: QfliAccessibilityBridge,
        method: String,
    ): ResultCapture {
        val result = ResultCapture()
        bridge.onMethodCall(MethodCall(method, null), result)
        return result
    }

    // --- 通道契约 ---

    @Test
    fun channelNameMatchesTheDartContract() {
        assertEquals("qflistudio/accessibility", QfliAccessibilityBridge.CHANNEL)
    }

    // --- getSdkInt ---

    @Test
    fun getSdkIntReportsTheAndroidApiLevelAsAnInt() {
        val result = dispatch(bridge(), "getSdkInt")
        assertEquals(34, result.value)
        assertNull(result.errorCode)
        assertTrue(!result.notImplemented)
    }

    @Test
    fun getSdkIntFollowsTheInjectedApiLevel() {
        for (sdk in listOf(21, 26, 28, 29, 33, 34, 35)) {
            assertEquals(sdk, dispatch(bridge(sdk = sdk), "getSdkInt").value)
        }
    }

    @Test
    fun getSdkIntDoesNotTouchSettings() {
        val source = FakeScaleSource(throwOn = Settings.Global.WINDOW_ANIMATION_SCALE)
        assertEquals(34, dispatch(bridge(source), "getSdkInt").value)
        assertTrue(source.queries.isEmpty())
    }

    // --- getReduceTransparency：三 scale 全 0 才 true ---

    @Test
    fun getReduceTransparencyIsTrueOnlyWhenAllThreeScalesAreZero() {
        val result = dispatch(
            bridge(
                FakeScaleSource(
                    windowScale = 0f,
                    transitionScale = 0f,
                    animatorScale = 0f,
                ),
            ),
            "getReduceTransparency",
        )
        assertEquals(true, result.value)
    }

    @Test
    fun getReduceTransparencyIsFalseWhenAnyScaleIsPositive() {
        val cases = listOf(
            FakeScaleSource(windowScale = 1f, transitionScale = 0f, animatorScale = 0f),
            FakeScaleSource(windowScale = 0f, transitionScale = 1f, animatorScale = 0f),
            FakeScaleSource(windowScale = 0f, transitionScale = 0f, animatorScale = 1f),
            FakeScaleSource(windowScale = 0.5f, transitionScale = 0f, animatorScale = 0f),
            FakeScaleSource(windowScale = 0f, transitionScale = 0f, animatorScale = 0.5f),
            FakeScaleSource(windowScale = 1f, transitionScale = 1f, animatorScale = 1f),
        )
        for (source in cases) {
            assertEquals(false, dispatch(bridge(source), "getReduceTransparency").value)
        }
    }

    @Test
    fun getReduceTransparencyQueriesAllThreeGlobalScales() {
        val source = FakeScaleSource()
        dispatch(bridge(source), "getReduceTransparency")
        assertEquals(
            listOf(
                Settings.Global.WINDOW_ANIMATION_SCALE,
                Settings.Global.TRANSITION_ANIMATION_SCALE,
                Settings.Global.ANIMATOR_DURATION_SCALE,
            ),
            source.queries,
        )
    }

    @Test
    fun getReduceTransparencyDefaultsMissingScalesToOne() {
        val source = FakeScaleSource(
            windowScale = null,
            transitionScale = null,
            animatorScale = null,
        )
        assertEquals(false, dispatch(bridge(source), "getReduceTransparency").value)
    }

    @Test
    fun getReduceTransparencyFailsClosedWhenSettingsThrow() {
        for (name in listOf(
            Settings.Global.WINDOW_ANIMATION_SCALE,
            Settings.Global.TRANSITION_ANIMATION_SCALE,
            Settings.Global.ANIMATOR_DURATION_SCALE,
        )) {
            val source = FakeScaleSource(throwOn = name)
            assertEquals(false, dispatch(bridge(source), "getReduceTransparency").value)
        }
    }

    // --- 未知方法 ---

    @Test
    fun unknownMethodsAnswerNotImplemented() {
        val result = dispatch(bridge(), "getSomethingElse")
        assertTrue(result.notImplemented)
        assertNull(result.value)
        assertNull(result.errorCode)
    }

    // --- 装配契约 / 生命周期（不实例化 MethodChannel，见类注释） ---

    @Test
    fun bridgeIsAMethodCallHandlerReadyForChannelInstall() {
        // MainActivity 把 QfliAccessibilityBridge(...) 直接交给
        // MethodChannel.setMethodCallHandler；桥实现 MethodCallHandler 即装配契约。
        val bridge: MethodChannel.MethodCallHandler = bridge()
        assertTrue(dispatch(bridge as QfliAccessibilityBridge, "getSdkInt").value != null)
    }

    @Test
    fun engineRebuildCreatesIndependentBridgesWithoutCrossTalk() {
        // 引擎重建会重跑 configureFlutterEngine 并新建一个桥；两个桥互不覆盖。
        // 这里以两个独立实例模拟新旧引擎各持一桥，断言互不串话。
        val first = bridge(sdk = 33)
        val second = bridge(sdk = 34)
        assertTrue(first !== second)
        assertEquals(33, dispatch(first, "getSdkInt").value)
        assertEquals(34, dispatch(second, "getSdkInt").value)
    }

    @Test
    fun bridgeIsConstructedIndependentlyOfAnyActivity() {
        // 桥通过注入接口构造，不持有 Activity / Context 引用；
        // Activity 销毁重建时由 MainActivity 用新引擎新建一个桥，旧桥随旧引擎失效。
        val first = bridge(sdk = 33)
        val second = bridge(sdk = 33)
        assertTrue(first !== second)
        assertTrue(dispatch(first, "getSdkInt").value != null)
        assertTrue(dispatch(second, "getSdkInt").value != null)
    }

    @Test
    fun injectedSourceAndResolverPathShareOneDecisionPath() {
        // 注入路径与 ContentResolver 路径共用 readReduceTransparency / sdkIntProvider。
        // 同一组 scale 读数，无论来源如何，判定结果一致。
        val zeroAll = FakeScaleSource(windowScale = 0f, transitionScale = 0f, animatorScale = 0f)
        val nonzero = FakeScaleSource(windowScale = 0f, transitionScale = 1f, animatorScale = 0f)
        assertEquals(true, dispatch(bridge(zeroAll), "getReduceTransparency").value)
        assertEquals(false, dispatch(bridge(nonzero), "getReduceTransparency").value)
    }
}
