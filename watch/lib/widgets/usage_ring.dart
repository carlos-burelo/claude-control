import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../core/models.dart';
import '../core/theme.dart';

({Color light, Color base}) ringPalette(UsageLevel level) => switch (level) {
  UsageLevel.normal => (light: AppColors.coralLight, base: AppColors.coral),
  UsageLevel.warning => (light: AppColors.amberLight, base: AppColors.amber),
  UsageLevel.critical => (light: AppColors.redLight, base: AppColors.red),
};

const double kRingBox = 149;
const double kRingOuter = 64.5;
const double kRingStroke = 10.5;

double _ringFraction(int percent) => percent.clamp(0, 100) / 100.0;

/// Anillo de progreso con el porcentaje en el centro.
class RingView extends StatelessWidget {
  const RingView({
    super.key,
    required this.unit,
    required this.percent,
    required this.level,
    required this.label,
    required this.sublabel,
  });

  final double unit;
  final int percent;
  final UsageLevel level;
  final String label;
  final String sublabel;

  @override
  Widget build(BuildContext context) {
    final palette = ringPalette(level);
    return TweenAnimationBuilder<double>(
      tween: Tween<double>(begin: 0, end: _ringFraction(percent)),
      duration: const Duration(milliseconds: 950),
      curve: Curves.easeOutCubic,
      builder: (context, value, _) {
        return CustomPaint(
          painter: RingPainter(progress: value, level: level, unit: unit),
          child: Center(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  label,
                  style: TextStyle(
                    fontSize: 9.5 * unit,
                    fontWeight: FontWeight.w600,
                    letterSpacing: 1.45 * unit,
                    height: 1.1,
                    color: AppColors.textSecondary,
                  ),
                ),
                SizedBox(height: 1.5 * unit),
                SizedBox(
                  width: 86 * unit,
                  height: 46 * unit,
                  child: FittedBox(
                    fit: BoxFit.scaleDown,
                    child: Text(
                      '$percent%',
                      maxLines: 1,
                      style: TextStyle(
                        fontFamily: AppFonts.serif,
                        fontSize: 45 * unit,
                        fontWeight: FontWeight.w500,
                        height: 1.0,
                        letterSpacing: -0.6 * unit,
                        color: AppColors.cream,
                      ),
                    ),
                  ),
                ),
                SizedBox(height: 1.5 * unit),
                Text(
                  sublabel,
                  style: TextStyle(
                    fontSize: 9.9 * unit,
                    fontWeight: FontWeight.w500,
                    height: 1.1,
                    color: sublabel == 'límite alcanzado'
                        ? palette.base
                        : AppColors.textSecondary,
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }
}

class RingPainter extends CustomPainter {
  RingPainter({
    required this.progress,
    required this.level,
    required this.unit,
  });

  final double progress;
  final UsageLevel level;
  final double unit;

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);
    final stroke = kRingStroke * unit;
    final radius = (kRingOuter - kRingStroke / 2) * unit;
    final rect = Rect.fromCircle(center: center, radius: radius);
    final palette = ringPalette(level);

    canvas.drawCircle(
      center,
      radius,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = stroke
        ..color = AppColors.track,
    );

    final value = progress.clamp(0.0, 1.0);
    if (value <= 0.0008) {
      final dot = Offset(center.dx, center.dy - radius);
      canvas.drawCircle(
        dot,
        stroke * 0.62,
        Paint()
          ..color = palette.base.withValues(alpha: 0.35)
          ..maskFilter = MaskFilter.blur(BlurStyle.normal, 3.5 * unit),
      );
      canvas.drawCircle(dot, stroke / 2, Paint()..color = palette.base);
      return;
    }

    final sweep = 2 * math.pi * value;
    const start = -math.pi / 2;
    canvas.drawArc(
      rect,
      start,
      sweep,
      false,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = stroke
        ..strokeCap = StrokeCap.round
        ..color = palette.base.withValues(alpha: 0.38)
        ..maskFilter = MaskFilter.blur(BlurStyle.normal, 5.0 * unit),
    );
    final shader = SweepGradient(
      startAngle: start,
      endAngle: start + math.max(sweep, 0.4),
      colors: [palette.light, palette.base],
      stops: const [0.0, 1.0],
    ).createShader(rect);
    canvas.drawArc(
      rect,
      start,
      sweep,
      false,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = stroke
        ..strokeCap = StrokeCap.round
        ..shader = shader,
    );
  }

  @override
  bool shouldRepaint(covariant RingPainter oldDelegate) =>
      oldDelegate.progress != progress ||
      oldDelegate.level != level ||
      oldDelegate.unit != unit;
}

class LoadingRing extends StatefulWidget {
  const LoadingRing({super.key, required this.unit});

  final double unit;

  @override
  State<LoadingRing> createState() => _LoadingRingState();
}

class _LoadingRingState extends State<LoadingRing>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1400),
  )..repeat();

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return CustomPaint(
      painter: _LoadingRingPainter(animation: _controller, unit: widget.unit),
      child: Center(
        child: Text(
          'Cargando…',
          style: TextStyle(
            fontSize: 10.2 * widget.unit,
            fontWeight: FontWeight.w500,
            color: AppColors.textSecondary,
          ),
        ),
      ),
    );
  }
}

class _LoadingRingPainter extends CustomPainter {
  _LoadingRingPainter({required this.animation, required this.unit})
    : super(repaint: animation);

  final Animation<double> animation;
  final double unit;

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);
    final stroke = kRingStroke * unit;
    final radius = (kRingOuter - kRingStroke / 2) * unit;
    final rect = Rect.fromCircle(center: center, radius: radius);

    canvas.drawCircle(
      center,
      radius,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = stroke
        ..color = AppColors.track,
    );

    final start = -math.pi / 2 + animation.value * 2 * math.pi;
    const sweep = math.pi * 0.42;
    canvas.drawArc(
      rect,
      start,
      sweep,
      false,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = stroke
        ..strokeCap = StrokeCap.round
        ..color = AppColors.coral.withValues(alpha: 0.35)
        ..maskFilter = MaskFilter.blur(BlurStyle.normal, 4.5 * unit),
    );
    canvas.drawArc(
      rect,
      start,
      sweep,
      false,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = stroke
        ..strokeCap = StrokeCap.round
        ..color = AppColors.coralLight,
    );
  }

  @override
  bool shouldRepaint(covariant _LoadingRingPainter oldDelegate) => false;
}

/// Anillo decorativo para las pantallas de bienvenida y estado.
class DecorRing extends StatefulWidget {
  const DecorRing({
    super.key,
    required this.unit,
    required this.outerRadius,
    required this.stroke,
    required this.colors,
    required this.child,
    this.progress = 0.72,
    this.spinning = false,
  });

  final double unit;
  final double outerRadius;
  final double stroke;
  final List<Color> colors;
  final Widget child;
  final double progress;
  final bool spinning;

  @override
  State<DecorRing> createState() => _DecorRingState();
}

class _DecorRingState extends State<DecorRing>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1300),
  );

  @override
  void initState() {
    super.initState();
    if (widget.spinning) _controller.repeat();
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return CustomPaint(
      painter: _DecorRingPainter(
        unit: widget.unit,
        outerRadius: widget.outerRadius,
        stroke: widget.stroke,
        colors: widget.colors,
        progress: widget.progress,
        spinning: widget.spinning,
        animation: _controller,
      ),
      child: Center(child: widget.child),
    );
  }
}

class _DecorRingPainter extends CustomPainter {
  _DecorRingPainter({
    required this.unit,
    required this.outerRadius,
    required this.stroke,
    required this.colors,
    required this.progress,
    required this.spinning,
    required this.animation,
  }) : super(repaint: animation);

  final double unit;
  final double outerRadius;
  final double stroke;
  final List<Color> colors;
  final double progress;
  final bool spinning;
  final Animation<double> animation;

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);
    final strokePx = stroke * unit;
    final radius = outerRadius * unit - strokePx / 2;
    final rect = Rect.fromCircle(center: center, radius: radius);

    canvas.drawCircle(
      center,
      radius,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = strokePx
        ..color = AppColors.track,
    );

    var start = -math.pi / 2;
    final double sweep;
    if (spinning) {
      start += animation.value * 2 * math.pi;
      sweep = math.pi * 0.55;
    } else {
      sweep = 2 * math.pi * progress.clamp(0.0, 1.0);
    }
    if (sweep <= 0.0008) return;

    canvas.drawArc(
      rect,
      start,
      sweep,
      false,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = strokePx
        ..strokeCap = StrokeCap.round
        ..color = colors.last.withValues(alpha: 0.38)
        ..maskFilter = MaskFilter.blur(BlurStyle.normal, 4.0 * unit),
    );
    final shader = SweepGradient(
      startAngle: start,
      endAngle: start + math.max(sweep, 0.4),
      colors: colors,
      stops: const [0.0, 1.0],
    ).createShader(rect);
    canvas.drawArc(
      rect,
      start,
      sweep,
      false,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = strokePx
        ..strokeCap = StrokeCap.round
        ..shader = shader,
    );
  }

  @override
  bool shouldRepaint(covariant _DecorRingPainter oldDelegate) =>
      oldDelegate.unit != unit ||
      oldDelegate.outerRadius != outerRadius ||
      oldDelegate.stroke != stroke ||
      oldDelegate.progress != progress ||
      oldDelegate.spinning != spinning ||
      oldDelegate.colors != colors;
}
