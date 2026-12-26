package com.azurekiln.qflistudio

import android.content.ContentResolver
import android.os.Build
import android.provider.Settings
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

/**
 * 「无障碍能力」通道 `qflistudio/accessibility` 的安卓实现。
 *
 * 与 Dart 侧 `qfli_glass_preference.dart` 的契约逐字对齐：
 *   - `getSdkInt`：返回 `Build.VERSION.SDK_INT`，玻璃按 API 29 划分 Impeller。
 *   - `getReduceTransparency`：系统动画关闭读数，三项 scale 都为 0 时按
 *     「降低透明度」处理，玻璃退回纯色。
 *
 * 来源真实性（Android 官方 API 事实，不接受固定假值）：
 *   - `Build.VERSION.SDK_INT` 是系统真实 API 级别，自 API 1 起可用。
 *   - Android 没有公开命名的「降低透明度」Settings 开关（那是 iOS 概念）。
 *     系统「开发者选项 > 关闭动画」把窗口、转场、动画时长三项 scale 全置 0，
 *     无障碍场景据此判定用户关闭了界面动画；玻璃模糊属于同类视觉效果，
 *     关闭动画时应一并退回纯色。
 *   - `Settings.Global.WINDOW_ANIMATION_SCALE`、`TRANSITION_ANIMATION_SCALE`、
 *     `ANIMATOR_DURATION_SCALE` 自 API 17 起开放读取，本工程 minSdk 更高，
 *     无条件可用。
 *
 * 读取异常或任一值缺失时按 false 回退，与 Dart 侧 fail-closed 一致。
 */
class QfliAccessibilityBridge(
    private val scaleSource: AnimationScaleSource,
    private val sdkIntProvider: () -> Int,
) : MethodChannel.MethodCallHandler {

    /** 读系统动画 scale 的最小接口，测试里注入假实现。 */
    fun interface AnimationScaleSource {
        fun readGlobalFloat(name: String, default: Float): Float
    }

    constructor(contentResolver: ContentResolver) : this(
        scaleSource = AnimationScaleSource { name, default ->
            Settings.Global.getFloat(contentResolver, name, default)
        },
        sdkIntProvider = { Build.VERSION.SDK_INT },
    )

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "getSdkInt" -> result.success(sdkIntProvider())
            "getReduceTransparency" -> result.success(readReduceTransparency())
            else -> result.notImplemented()
        }
    }

    private fun readReduceTransparency(): Boolean {
        return try {
            allZero(
                scaleSource.readGlobalFloat(Settings.Global.WINDOW_ANIMATION_SCALE, 1f),
                scaleSource.readGlobalFloat(
                    Settings.Global.TRANSITION_ANIMATION_SCALE,
                    1f,
                ),
                scaleSource.readGlobalFloat(Settings.Global.ANIMATOR_DURATION_SCALE, 1f),
            )
        } catch (_: Exception) {
            false
        }
    }

    private fun allZero(vararg values: Float): Boolean = values.all { it == 0f }

    companion object {
        const val CHANNEL = "qflistudio/accessibility"
    }
}
