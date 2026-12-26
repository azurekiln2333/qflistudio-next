import 'package:flutter/material.dart';

import 'symbols.dart';

class SymIcon extends StatelessWidget {
  const SymIcon(this.sym, {this.size, this.color, super.key});

  final Sym sym;
  final double? size;
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final theme = IconTheme.of(context);
    final s = size ?? theme.size ?? 24;
    return SizedBox.square(
      dimension: s,
      child: CustomPaint(
        painter: _SymPainter(sym, color ?? theme.color ?? Colors.black),
      ),
    );
  }
}

class _SymPainter extends CustomPainter {
  const _SymPainter(this.sym, this.color);

  final Sym sym;
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 960);
    canvas.drawPath(symPath(sym), Paint()..color = color);
  }

  @override
  bool shouldRepaint(_SymPainter old) => old.sym != sym || old.color != color;
}
