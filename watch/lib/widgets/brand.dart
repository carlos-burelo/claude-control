import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../core/theme.dart';

/// Estrella de Claude dibujada con Canvas.
class SparkIcon extends StatelessWidget {
  const SparkIcon({super.key, this.color = AppColors.coral, this.size = 12});

  final Color color;
  final double size;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: size,
      height: size,
      child: CustomPaint(painter: _SparkPainter(color)),
    );
  }
}

class _SparkPainter extends CustomPainter {
  _SparkPainter(this.color);

  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);
    final radius = size.width / 2;
    final paint = Paint()
      ..color = color
      ..strokeWidth = size.width * 0.16
      ..strokeCap = StrokeCap.round;
    const angles = [-92.0, -56.0, -22.0, 14.0, 50.0, 88.0, 130.0, 162.0];
    const lengths = [1.0, 0.72, 0.92, 0.78, 1.0, 0.74, 0.9, 0.68];
    for (var i = 0; i < angles.length; i++) {
      final angle = angles[i] * math.pi / 180;
      final direction = Offset(math.cos(angle), math.sin(angle));
      canvas.drawLine(
        center + direction * (radius * 0.06),
        center + direction * (radius * lengths[i]),
        paint,
      );
    }
  }

  @override
  bool shouldRepaint(covariant _SparkPainter oldDelegate) =>
      oldDelegate.color != color;
}

/// Cabecera: ✳ CLAUDE · PLAN (o un punto ámbar si los datos están desactualizados).
class BrandHeader extends StatelessWidget {
  const BrandHeader({
    super.key,
    required this.unit,
    this.plan,
    this.stale = false,
  });

  final double unit;
  final String? plan;
  final bool stale;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        SparkIcon(size: 11.5 * unit),
        SizedBox(width: 5.5 * unit),
        Text(
          'CLAUDE',
          style: TextStyle(
            fontFamily: AppFonts.serif,
            fontSize: 10.6 * unit,
            fontWeight: FontWeight.w600,
            letterSpacing: 1.9 * unit,
            height: 1.0,
            color: AppColors.cream,
          ),
        ),
        if (stale)
          Padding(
            padding: EdgeInsets.only(left: 6 * unit),
            child: Container(
              width: 5 * unit,
              height: 5 * unit,
              decoration: const BoxDecoration(
                color: AppColors.amber,
                shape: BoxShape.circle,
              ),
            ),
          )
        else if (plan != null)
          Text(
            ' · ${plan!.toUpperCase()}',
            style: TextStyle(
              fontSize: 8.6 * unit,
              fontWeight: FontWeight.w600,
              letterSpacing: 1.1 * unit,
              height: 1.0,
              color: AppColors.textSecondary,
            ),
          ),
      ],
    );
  }
}

class PageDots extends StatelessWidget {
  const PageDots({
    super.key,
    required this.count,
    required this.index,
    required this.unit,
  });

  final int count;
  final int index;
  final double unit;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: List.generate(count, (i) {
        final active = i == index;
        return AnimatedContainer(
          duration: const Duration(milliseconds: 220),
          curve: Curves.easeOutCubic,
          margin: EdgeInsets.symmetric(horizontal: 3.2 * unit),
          width: (active ? 12.5 : 4.4) * unit,
          height: 4.4 * unit,
          decoration: BoxDecoration(
            color: active ? AppColors.coral : const Color(0xFF403933),
            borderRadius: BorderRadius.circular(4 * unit),
          ),
        );
      }),
    );
  }
}

/// Fondo negro OLED con un resplandor cálido detrás del anillo.
class BackgroundGlow extends StatelessWidget {
  const BackgroundGlow({super.key});

  @override
  Widget build(BuildContext context) {
    return const ColoredBox(
      color: AppColors.bg,
      child: DecoratedBox(
        decoration: BoxDecoration(
          gradient: RadialGradient(
            center: Alignment(0, -0.03),
            radius: 0.72,
            colors: [Color(0x26D97757), Color(0x0DD97757), Color(0x00D97757)],
            stops: [0.0, 0.5, 1.0],
          ),
        ),
      ),
    );
  }
}
