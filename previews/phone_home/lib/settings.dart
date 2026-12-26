import 'package:flutter/material.dart';
import 'package:flutter/scheduler.dart';

import 'data.dart';
import 'glass.dart';
import 'sheets.dart';
import 'tokens.dart';

/// 预览版自己的开关，正式应用里不会有圆角这一项。
class PreviewSettings extends ChangeNotifier {
  ThemeMode mode = ThemeMode.system;
  bool glass = QfliGlass.defaultEnabled;
  double radius = QfliTokens.defaultRadius;
  bool meter = false;

  void update(VoidCallback change) {
    change();
    notifyListeners();
  }
}

class SettingsView extends StatelessWidget {
  const SettingsView({required this.settings, required this.store, super.key});

  final PreviewSettings settings;
  final PreviewStore store;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final padding = MediaQuery.paddingOf(context);
    Widget item(String title, Widget control) => Container(
      margin: const EdgeInsets.only(bottom: 8),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(color: t.card, borderRadius: t.corners),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(title, style: qfliText(16, 600, color: t.ink)),
          const SizedBox(height: 12),
          control,
        ],
      ),
    );
    return ListView(
      padding: EdgeInsets.fromLTRB(16, padding.top + 20, 16, padding.bottom + 24),
      children: [
        Text('调样子', style: qfliText(32, 600, height: 1.25, color: t.ink)),
        const SizedBox(height: 16),
        item(
          '外观',
          _Choice(
            values: const {
              ThemeMode.system: '跟随系统',
              ThemeMode.light: '浅色',
              ThemeMode.dark: '深色',
            },
            selected: settings.mode,
            onChanged: (v) => settings.update(() => settings.mode = v),
          ),
        ),
        item(
          '顶栏、底栏和弹层',
          _Choice(
            values: const {true: '玻璃', false: '纯色'},
            selected: settings.glass,
            onChanged: (v) => settings.update(() => settings.glass = v),
          ),
        ),
        item(
          '圆角',
          _Choice<double>(
            values: {4: '4', 6: '6', 8: '8', 10: '10'},
            selected: settings.radius,
            onChanged: (v) => settings.update(() => settings.radius = v),
          ),
        ),
        item(
          '滑动流不流畅',
          _Choice(
            values: const {false: '不看', true: '显示最慢一帧'},
            selected: settings.meter,
            onChanged: (v) => settings.update(() => settings.meter = v),
          ),
        ),
        // 演示首页顶行的各种提示状态。预览专用，正式应用没有这一项。
        ListenableBuilder(
          listenable: store,
          builder: (context, _) => item(
            '演示首页提示',
            FilledButton.tonal(
              onPressed: () => showQfliSheet<void>(
                context,
                (_) => FilterValueSheet(
                  title: '演示首页提示',
                  values: [
                    for (final n in HomeNotice.values) n.label,
                  ],
                  selected: store.notice?.label,
                  onPick: (label) {
                    store.showNotice(switch (label) {
                      null => null,
                      final s => HomeNotice.values.firstWhere((n) => n.label == s),
                    });
                  },
                ),
              ),
              child: Text(store.notice?.label ?? '无'),
            ),
          ),
        ),
      ],
    );
  }
}

class _Choice<T extends Object> extends StatelessWidget {
  const _Choice({
    required this.values,
    required this.selected,
    required this.onChanged,
  });

  final Map<T, String> values;
  final T selected;
  final ValueChanged<T> onChanged;

  @override
  Widget build(BuildContext context) => SegmentedButton<T>(
    showSelectedIcon: false,
    segments: [
      for (final e in values.entries)
        ButtonSegment(value: e.key, label: Text(e.value)),
    ],
    selected: {selected},
    onSelectionChanged: (v) => onChanged(v.first),
  );
}

/// 最近一秒里最慢的一帧。60 帧的屏要低于 16.7 毫秒，120 帧的要低于 8.3 毫秒。
class FrameMeter extends StatefulWidget {
  const FrameMeter({super.key});

  @override
  State<FrameMeter> createState() => _FrameMeterState();
}

class _FrameMeterState extends State<FrameMeter> {
  double _worst = 0;
  int _frames = 0;

  void _onTimings(List<FrameTiming> timings) {
    if (timings.length < 2 || !mounted) return;
    var worst = 0;
    for (final f in timings) {
      final slow = f.buildDuration > f.rasterDuration
          ? f.buildDuration
          : f.rasterDuration;
      if (slow.inMicroseconds > worst) worst = slow.inMicroseconds;
    }
    setState(() {
      _worst = worst / 1000;
      _frames = timings.length;
    });
  }

  @override
  void initState() {
    super.initState();
    SchedulerBinding.instance.addTimingsCallback(_onTimings);
  }

  @override
  void dispose() {
    SchedulerBinding.instance.removeTimingsCallback(_onTimings);
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return IgnorePointer(
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
        decoration: BoxDecoration(color: t.ink, borderRadius: t.corners),
        child: Text(
          '$_frames 帧，最慢 ${_worst.toStringAsFixed(1)} 毫秒',
          style: qfliText(12, 600, color: t.bg, tabular: true),
        ),
      ),
    );
  }
}
