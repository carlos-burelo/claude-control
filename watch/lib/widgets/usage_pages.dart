import 'dart:ui' as ui;

import 'package:material_ui/material_ui.dart';

import '../core/models.dart';
import '../core/theme.dart';
import 'usage_ring.dart';

const double _ringLeft = 101.6 - kRingBox / 2;
const double _ringTop = 98.5 - kRingBox / 2;

/// Página con el anillo grande: Sesión (5 h) o Semanal.
class StatPage extends StatelessWidget {
  const StatPage({
    super.key,
    required this.unit,
    required this.label,
    required this.window,
    required this.level,
    required this.sublabel,
  });

  final double unit;
  final String label;
  final UsageWindow window;
  final UsageLevel level;
  final String sublabel;

  @override
  Widget build(BuildContext context) {
    return Stack(
      children: [
        Positioned(
          left: _ringLeft * unit,
          top: _ringTop * unit,
          width: kRingBox * unit,
          height: kRingBox * unit,
          child: RingView(
            unit: unit,
            percent: window.percent,
            level: level,
            label: label,
            sublabel: sublabel,
          ),
        ),
      ],
    );
  }
}

/// Página con el desglose semanal por superficie.
class BreakdownPage extends StatelessWidget {
  const BreakdownPage({super.key, required this.unit, required this.data});

  final double unit;
  final UsageData data;

  @override
  Widget build(BuildContext context) {
    final items = data.breakdown.take(4).toList();
    return Padding(
      padding: EdgeInsets.only(
        left: 33 * unit,
        right: 33 * unit,
        top: 34 * unit,
        bottom: 36 * unit,
      ),
      child: Column(
        children: [
          Text(
            'DESGLOSE SEMANAL',
            style: TextStyle(
              fontSize: 9.2 * unit,
              fontWeight: FontWeight.w600,
              letterSpacing: 1.5 * unit,
              height: 1.0,
              color: AppColors.textSecondary,
            ),
          ),
          SizedBox(height: 9 * unit),
          Expanded(
            child: items.isEmpty
                ? Center(
                    child: Text(
                      'Sin desglose disponible',
                      textAlign: TextAlign.center,
                      style: TextStyle(
                        fontSize: 10 * unit,
                        color: AppColors.textMuted,
                      ),
                    ),
                  )
                : Column(
                    mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                    children: [
                      for (final item in items)
                        _BreakdownRow(unit: unit, item: item, data: data),
                    ],
                  ),
          ),
        ],
      ),
    );
  }
}

class _BreakdownRow extends StatelessWidget {
  const _BreakdownRow({
    required this.unit,
    required this.item,
    required this.data,
  });

  final double unit;
  final BreakdownItem item;
  final UsageData data;

  @override
  Widget build(BuildContext context) {
    final percent = item.percent;
    final active = percent > 0;
    final palette = ringPalette(data.levelFor(percent));
    final fraction = percent.clamp(0, 100) / 100.0;

    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            Expanded(
              child: Text(
                item.label,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 11.2 * unit,
                  fontWeight: active ? FontWeight.w600 : FontWeight.w500,
                  height: 1.1,
                  color: active ? AppColors.cream : AppColors.textMuted,
                ),
              ),
            ),
            SizedBox(width: 6 * unit),
            Text(
              '$percent%',
              style: TextStyle(
                fontSize: 11.2 * unit,
                fontWeight: FontWeight.w700,
                height: 1.1,
                color: active ? AppColors.cream : AppColors.textMuted,
                fontFeatures: const [ui.FontFeature.tabularFigures()],
              ),
            ),
          ],
        ),
        SizedBox(height: 3.4 * unit),
        SizedBox(
          height: 5 * unit,
          child: TweenAnimationBuilder<double>(
            tween: Tween<double>(begin: 0, end: fraction),
            duration: const Duration(milliseconds: 850),
            curve: Curves.easeOutCubic,
            builder: (context, value, _) {
              return LayoutBuilder(
                builder: (context, constraints) {
                  return Stack(
                    children: [
                      Positioned.fill(
                        child: DecoratedBox(
                          decoration: BoxDecoration(
                            color: AppColors.track,
                            borderRadius: BorderRadius.circular(9 * unit),
                          ),
                        ),
                      ),
                      if (value > 0.001)
                        Positioned(
                          left: 0,
                          top: 0,
                          bottom: 0,
                          width: constraints.maxWidth * value,
                          child: DecoratedBox(
                            decoration: BoxDecoration(
                              borderRadius: BorderRadius.circular(9 * unit),
                              gradient: LinearGradient(
                                colors: [palette.light, palette.base],
                              ),
                            ),
                          ),
                        ),
                    ],
                  );
                },
              );
            },
          ),
        ),
      ],
    );
  }
}
