import 'package:material_ui/material_ui.dart';

import '../../core/formatters.dart';
import '../../core/models.dart';
import '../../core/theme.dart';
import '../../widgets/brand.dart';

/// Pantalla de cuenta (mantener pulsada la esfera): plan, estado de la
/// sincronización con el teléfono y caducidad de la sesión.
class AccountScreen extends StatelessWidget {
  const AccountScreen({super.key, required this.data, required this.offline});

  final UsageData? data;
  final bool offline;

  @override
  Widget build(BuildContext context) {
    final plan = data?.planLabel ?? 'Claude';
    final synced = data != null && !offline;
    final accent = synced ? AppColors.mint : AppColors.amber;
    final status = data == null
        ? 'Sin datos del teléfono'
        : synced
        ? 'Sincronizado con tu teléfono'
        : 'Datos de ${formatAgo(data!.updatedAt)}';
    final expiry = data?.renewableUntilDate;

    return Scaffold(
      backgroundColor: AppColors.bg,
      body: Stack(
        children: [
          const Positioned.fill(child: BackgroundGlow()),
          SafeArea(
            child: SingleChildScrollView(
              padding: const EdgeInsets.fromLTRB(20, 14, 20, 12),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      const SparkIcon(size: 10.5),
                      const SizedBox(width: 5),
                      Text(
                        'CUENTA',
                        style: TextStyle(
                          fontSize: 9.2,
                          fontWeight: FontWeight.w600,
                          letterSpacing: 1.7,
                          height: 1.0,
                          color: AppColors.textSecondary,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 5),
                  Text(
                    plan,
                    textAlign: TextAlign.center,
                    style: TextStyle(
                      fontFamily: AppFonts.serif,
                      fontSize: 22,
                      fontWeight: FontWeight.w500,
                      height: 1.05,
                      color: AppColors.cream,
                    ),
                  ),
                  const SizedBox(height: 6),
                  Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 10,
                      vertical: 4.5,
                    ),
                    decoration: BoxDecoration(
                      color: accent.withValues(alpha: 0.10),
                      borderRadius: BorderRadius.circular(20),
                      border: Border.all(
                        color: accent.withValues(alpha: 0.35),
                        width: 0.8,
                      ),
                    ),
                    child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Container(
                          width: 5.5,
                          height: 5.5,
                          decoration: BoxDecoration(
                            color: accent,
                            shape: BoxShape.circle,
                          ),
                        ),
                        const SizedBox(width: 6),
                        Text(
                          status,
                          style: TextStyle(
                            fontSize: 9.6,
                            fontWeight: FontWeight.w600,
                            height: 1.1,
                            color: accent,
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 7),
                  const Text(
                    'Datos desde Uso Claude en tu teléfono. Sin tokens en el reloj.',
                    textAlign: TextAlign.center,
                    style: TextStyle(
                      fontSize: 10,
                      height: 1.3,
                      color: AppColors.textSecondary,
                    ),
                  ),
                  if (expiry != null) ...[
                    const SizedBox(height: 4),
                    Text(
                      'Renovable hasta el ${formatShortDate(expiry)}',
                      textAlign: TextAlign.center,
                      style: const TextStyle(
                        fontSize: 9.2,
                        height: 1.2,
                        color: AppColors.textMuted,
                      ),
                    ),
                  ],
                  const SizedBox(height: 10),
                  SizedBox(
                    width: double.infinity,
                    child: OutlinedButton(
                      onPressed: () => Navigator.of(context).pop(false),
                      style: OutlinedButton.styleFrom(
                        minimumSize: const Size.fromHeight(36),
                        padding: EdgeInsets.zero,
                        foregroundColor: AppColors.cream,
                        backgroundColor: AppColors.surface,
                        side: const BorderSide(color: AppColors.surfaceBorder),
                        shape: const StadiumBorder(),
                        textStyle: const TextStyle(
                          fontSize: 11.5,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                      child: const Text('Volver'),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}
