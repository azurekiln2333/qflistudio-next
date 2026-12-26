import 'dart:math' as math;

import 'package:flutter/material.dart';

import 'data.dart';
import 'motion.dart';
import 'tokens.dart';

/// 浅底、浅字、深底、深字。同一个项目在哪台设备上都是同一格。
const List<List<Color>> avatarColors = [
  [Color(0xFFFFE0DD), Color(0xFF6E3330), Color(0xFF462A28), Color(0xFFFFC6C0)],
  [Color(0xFFFFE4D2), Color(0xFF6A3913), Color(0xFF442D1E), Color(0xFFFDCCAC)],
  [Color(0xFFF5E8CD), Color(0xFF5D4300), Color(0xFF3D3119), Color(0xFFEDD5A3)],
  [Color(0xFFD8F1DC), Color(0xFF1F542E), Color(0xFF233927), Color(0xFFB7E5BF)],
  [Color(0xFFCDF2F4), Color(0xFF00555A), Color(0xFF14393B), Color(0xFFA0E6EA)],
  [Color(0xFFD2EEFF), Color(0xFF004E6F), Color(0xFF1C3645), Color(0xFFABE0FF)],
  [Color(0xFFE8E6FF), Color(0xFF483F72), Color(0xFF322F47), Color(0xFFD6D0FF)],
  [Color(0xFFFCE0F2), Color(0xFF653456), Color(0xFF412A3A), Color(0xFFF8C6E6)],
];

/// 项目头像。在跑或等人的外面有五段环，下载中是一条进度，安静的只有方块。
class ProjectAvatar extends StatefulWidget {
  const ProjectAvatar(this.project, {this.size = 44, super.key});

  final Project project;
  final double size;

  @override
  State<ProjectAvatar> createState() => _ProjectAvatarState();
}

class _ProjectAvatarState extends State<ProjectAvatar>
    with SingleTickerProviderStateMixin {
  late final AnimationController _pulse = AnimationController(
    vsync: this,
    duration: QfliMotion.halfPulse,
  );

  void _sync() {
    // 减弱动态效果时不闪，正在做的那段画 running 实色。
    final run = widget.project.running && !QfliMotion.reduced(context);
    if (run && !_pulse.isAnimating) {
      _pulse.repeat(reverse: true);
    } else if (!run && _pulse.isAnimating) {
      _pulse
        ..stop()
        ..value = 0;
    }
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _sync();
  }

  @override
  void didUpdateWidget(ProjectAvatar oldWidget) {
    super.didUpdateWidget(oldWidget);
    _sync();
  }

  @override
  void dispose() {
    _pulse.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final p = widget.project;
    final dark = Theme.of(context).brightness == Brightness.dark;
    final colors = avatarColors[p.hue];
    final ring = p.job != null || p.local == LocalState.downloading;
    final box = Center(
      child: Container(
        width: widget.size * (ring ? .66 : .9),
        height: widget.size * (ring ? .66 : .9),
        alignment: Alignment.center,
        decoration: BoxDecoration(
          color: dark ? colors[2] : colors[0],
          borderRadius: t.corners,
        ),
        child: Text(
          p.name.characters.first,
          textScaler: TextScaler.noScaling,
          style: qfliText(
            widget.size * .36,
            650,
            height: 1.2,
            color: dark ? colors[3] : colors[1],
          ),
        ),
      ),
    );
    return ExcludeSemantics(
      child: SizedBox.square(
        dimension: widget.size,
        child: ring
            ? RepaintBoundary(
                child: CustomPaint(
                  painter: LoopRingPainter(
                    tokens: t,
                    job: p.job,
                    progress: p.job == null ? p.value / 100 : null,
                    pulse: _pulse,
                    reduced: QfliMotion.reduced(context),
                  ),
                  child: box,
                ),
              )
            : box,
      ),
    );
  }
}

class LoopRingPainter extends CustomPainter {
  LoopRingPainter({
    required this.tokens,
    required this.job,
    required this.progress,
    required this.pulse,
    required this.reduced,
  }) : step = job?.step,
       state = job?.state,
       super(repaint: pulse);

  final QfliTokens tokens;
  final Job? job;
  final int? step;
  final LoopState? state;
  final double? progress;
  final Animation<double> pulse;

  /// 系统开了减弱动态效果：正在做的那段用 running 实色，不闪。
  final bool reduced;

  static const double _sweep = 2 * math.pi * .135;
  static const double _top = -math.pi / 2;

  @override
  void paint(Canvas canvas, Size size) {
    final k = size.width / 56;
    final rect = Rect.fromCircle(
      center: size.center(Offset.zero),
      radius: 26 * k,
    );
    final paint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = (size.width < 30 ? 5 : 3.6) * k
      ..strokeCap = StrokeCap.round;
    if (progress case final double value) {
      canvas.drawArc(rect, 0, 2 * math.pi, false, paint..color = tokens.track);
      canvas.drawArc(
        rect,
        _top,
        2 * math.pi * value,
        false,
        paint..color = tokens.brand,
      );
      return;
    }
    for (var i = 0; i < 5; i++) {
      final color = i < step!
          ? tokens.brand
          : i > step!
          ? tokens.track
          : switch (state!) {
              LoopState.wait => tokens.waitFill,
              LoopState.failed => tokens.errorFill,
              // 减弱时实色 running，不闪。
              LoopState.run => reduced
                  ? tokens.running
                  : tokens.brand.withValues(
                      alpha: 1 - .75 * Curves.easeInOut.transform(pulse.value),
                    ),
            };
      if (i == step && state == LoopState.run) {
        canvas.drawArc(
          rect,
          _top + (4.5 + i * 72) * math.pi / 180,
          _sweep,
          false,
          paint..color = tokens.track,
        );
      }
      canvas.drawArc(
        rect,
        _top + (4.5 + i * 72) * math.pi / 180,
        _sweep,
        false,
        paint..color = color,
      );
    }
  }

  @override
  bool shouldRepaint(LoopRingPainter old) =>
      old.step != step ||
      old.state != state ||
      old.progress != progress ||
      old.reduced != reduced ||
      old.tokens != tokens;
}
