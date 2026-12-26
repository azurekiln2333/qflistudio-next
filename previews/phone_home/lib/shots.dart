import 'package:flutter/material.dart';

import 'tokens.dart';

/// 「等你」卡里直接摆出来的东西：成品画面、两个选项、失败日志。

class BudgetShot extends StatelessWidget {
  const BudgetShot({super.key});

  static const _ink = Color(0xFF14211E);
  static const _soft = Color(0xFF5B6B67);

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return ClipRRect(
      borderRadius: t.corners,
      child: ColoredBox(
        color: t.preview,
        child: SizedBox(
          height: 150,
          width: double.infinity,
          child: MediaQuery.withNoTextScaling(
            child: OverflowBox(
              alignment: Alignment.topCenter,
              minWidth: 0,
              minHeight: 0,
              maxHeight: 260,
              child: Container(
                width: 224,
                height: 240,
                margin: const EdgeInsets.only(top: 20),
                padding: const EdgeInsets.fromLTRB(16, 14, 16, 0),
                decoration: BoxDecoration(
                  color: Colors.white,
                  borderRadius: t.corners,
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text('十二月', style: qfliText(11, 400, color: _soft)),
                    const SizedBox(height: 6),
                    Text('本月还能花', style: qfliText(12, 400, color: _ink)),
                    Text(
                      '¥1,260',
                      style: qfliText(29, 700, height: 1.2, color: _ink, tabular: true),
                    ),
                    const SizedBox(height: 7),
                    const _Bar(value: .68),
                    const SizedBox(height: 5),
                    const _Pair('已花 ¥2,740', '预算 ¥4,000', size: 10, color: _soft),
                    const SizedBox(height: 10),
                    const _Pair('买菜', '-86', size: 12, color: _ink),
                    const SizedBox(height: 10),
                    const _Pair('地铁', '-12', size: 12, color: _ink),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _Bar extends StatelessWidget {
  const _Bar({required this.value});

  final double value;

  @override
  Widget build(BuildContext context) => CustomPaint(
    size: const Size(double.infinity, 6),
    painter: _BarPainter(value),
  );
}

class _BarPainter extends CustomPainter {
  const _BarPainter(this.value);

  final double value;

  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()
      ..strokeWidth = size.height
      ..strokeCap = StrokeCap.round;
    final y = size.height / 2;
    canvas.drawLine(
      Offset(y, y),
      Offset(size.width - y, y),
      paint..color = const Color(0xFFE3EFEB),
    );
    canvas.drawLine(
      Offset(y, y),
      Offset(size.width * value, y),
      paint..color = const Color(0xFF0D9E7A),
    );
  }

  @override
  bool shouldRepaint(_BarPainter old) => old.value != value;
}

class _Pair extends StatelessWidget {
  const _Pair(this.a, this.b, {required this.size, required this.color});

  final String a;
  final String b;
  final double size;
  final Color color;

  @override
  Widget build(BuildContext context) => Row(
    mainAxisAlignment: MainAxisAlignment.spaceBetween,
    children: [
      Text(a, style: qfliText(size, 400, color: color)),
      Text(b, style: qfliText(size, 500, color: color, tabular: true)),
    ],
  );
}

class WeatherChoices extends StatelessWidget {
  const WeatherChoices({required this.onChoose, super.key});

  final ValueChanged<String> onChoose;

  @override
  Widget build(BuildContext context) => Row(
    children: [
      Expanded(
        child: _Weather(
          name: '夜空蓝',
          color: const Color(0xFF1F3F73),
          wave: const Color(0xFF9CC5FF),
          onTap: () => onChoose('夜空蓝'),
        ),
      ),
      const SizedBox(width: 8),
      Expanded(
        child: _Weather(
          name: '纯黑省电',
          color: Colors.black,
          wave: const Color(0xFF8B8B8B),
          onTap: () => onChoose('纯黑省电'),
        ),
      ),
    ],
  );
}

class _Weather extends StatelessWidget {
  const _Weather({
    required this.name,
    required this.color,
    required this.wave,
    required this.onTap,
  });

  final String name;
  final Color color;
  final Color wave;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Semantics(
      button: true,
      label: '选$name',
      excludeSemantics: true,
      child: Material(
        color: color,
        shape: RoundedRectangleBorder(
          borderRadius: t.corners,
          side: BorderSide(color: t.outline, width: .75),
        ),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: onTap,
          splashColor: Colors.white24,
          highlightColor: Colors.white10,
          child: MediaQuery.withNoTextScaling(
            child: SizedBox(
              height: 126,
              child: CustomPaint(
                painter: _WavePainter(wave),
                child: Padding(
                  padding: const EdgeInsets.fromLTRB(15, 11, 15, 11),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        crossAxisAlignment: CrossAxisAlignment.baseline,
                        textBaseline: TextBaseline.alphabetic,
                        children: [
                          Text(
                            '7°',
                            style: qfliText(30, 500, height: 1.1, color: Colors.white),
                          ),
                          const SizedBox(width: 7),
                          Text(
                            '多云',
                            style: qfliText(12, 400, color: const Color(0xFFD5DCE6)),
                          ),
                        ],
                      ),
                      const Spacer(),
                      Text(name, style: qfliText(14, 600, color: Colors.white)),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _WavePainter extends CustomPainter {
  const _WavePainter(this.color);

  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    final w = size.width / 120;
    const top = 56.0;
    double y(double v) => top + v * .85;
    final path = Path()
      ..moveTo(0, y(24))
      ..cubicTo(18 * w, y(20), 26 * w, y(8), 44 * w, y(10))
      ..cubicTo(62 * w, y(12), 72 * w, y(26), 88 * w, y(20))
      ..cubicTo(104 * w, y(14), 110 * w, y(8), 120 * w, y(12));
    canvas.drawPath(
      path,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2
        ..color = color,
    );
  }

  @override
  bool shouldRepaint(_WavePainter old) => old.color != color;
}

class FailedLog extends StatelessWidget {
  const FailedLog({super.key});

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    TextStyle s(Color c) => qfliText(13, 400, height: 1.6, color: c, mono: true);
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      decoration: BoxDecoration(color: t.sunk, borderRadius: t.corners),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text('timer_drift_test', style: s(t.mute)),
          Text('锁屏 10 分钟再回来', style: s(t.mute)),
          Text('预期 600 秒，得到 478 秒', style: s(t.error)),
        ],
      ),
    );
  }
}
