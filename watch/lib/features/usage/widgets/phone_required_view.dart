import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../../../core/theme.dart';
import '../../../widgets/brand.dart';
import '../../../widgets/usage_ring.dart';

/// Pantalla cuando el reloj aún no tiene datos del teléfono: primer uso,
/// sesión cerrada o caducada en el teléfono, o teléfono desconectado.
class PhoneRequiredView extends StatelessWidget {
  const PhoneRequiredView({
    super.key,
    required this.needsReauth,
    required this.message,
    required this.onRetry,
  });

  final bool needsReauth;
  final String? message;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) {
        final side = math.min(constraints.maxWidth, constraints.maxHeight);
        final unit = side / 203.2;
        const outer = 24.0;
        const boxOuter = outer + 6.0;
        final hint = (message != null && message!.isNotEmpty)
            ? message!
            : (needsReauth
                  ? 'Inicia sesión de nuevo en Uso Claude en tu teléfono.'
                  : 'Abre Uso Claude en tu teléfono e inicia sesión.');
        return Stack(
          children: [
            const Positioned.fill(child: BackgroundGlow()),
            Positioned(
              left: 0,
              right: 0,
              top: 14.2 * unit,
              child: IgnorePointer(
                child: Center(child: BrandHeader(unit: unit)),
              ),
            ),
            Positioned(
              left: (101.6 - boxOuter) * unit,
              top: (55 - boxOuter) * unit,
              width: boxOuter * 2 * unit,
              height: boxOuter * 2 * unit,
              child: DecorRing(
                unit: unit,
                outerRadius: outer,
                stroke: 5.5,
                colors: const [AppColors.coralLight, AppColors.coral],
                progress: 0.72,
                child: Icon(
                  Icons.phone_android,
                  size: 19 * unit,
                  color: AppColors.coral,
                ),
              ),
            ),
            Positioned(
              left: 0,
              right: 0,
              top: 83.5 * unit,
              child: Text(
                needsReauth ? 'Sesión\ncaducada' : 'Conecta tu\nteléfono',
                textAlign: TextAlign.center,
                style: TextStyle(
                  fontFamily: AppFonts.serif,
                  fontSize: 17.8 * unit,
                  fontWeight: FontWeight.w500,
                  height: 1.04,
                  letterSpacing: -0.2 * unit,
                  color: AppColors.cream,
                ),
              ),
            ),
            Positioned(
              left: 0,
              right: 0,
              top: 122.5 * unit,
              child: Center(
                child: SizedBox(
                  width: 158 * unit,
                  child: Text(
                    hint,
                    textAlign: TextAlign.center,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      fontSize: 8.7 * unit,
                      fontWeight: FontWeight.w500,
                      height: 1.26,
                      color: AppColors.textSecondary,
                    ),
                  ),
                ),
              ),
            ),
            Positioned(
              left: (101.6 - 56) * unit,
              top: 147 * unit,
              width: 112 * unit,
              height: 32.5 * unit,
              child: FilledButton(
                onPressed: onRetry,
                style: FilledButton.styleFrom(
                  minimumSize: Size.fromHeight(32.5 * unit),
                  padding: EdgeInsets.symmetric(horizontal: 10 * unit),
                  elevation: 0,
                  backgroundColor: AppColors.coral,
                  foregroundColor: const Color(0xFF1B0E09),
                  shape: const StadiumBorder(),
                  textStyle: TextStyle(
                    fontSize: 12 * unit,
                    fontWeight: FontWeight.w700,
                    letterSpacing: 0.1 * unit,
                  ),
                ),
                child: const FittedBox(
                  fit: BoxFit.scaleDown,
                  child: Text('Reintentar', maxLines: 1),
                ),
              ),
            ),
            Positioned(
              left: 0,
              right: 0,
              top: 184.2 * unit,
              child: Center(
                child: SizedBox(
                  width: 100 * unit,
                  child: FittedBox(
                    fit: BoxFit.scaleDown,
                    child: Text(
                      'Bluetooth o Wi-Fi',
                      maxLines: 1,
                      style: TextStyle(
                        fontSize: 9 * unit,
                        fontWeight: FontWeight.w500,
                        height: 1.15,
                        color: AppColors.textMuted,
                      ),
                    ),
                  ),
                ),
              ),
            ),
          ],
        );
      },
    );
  }
}
