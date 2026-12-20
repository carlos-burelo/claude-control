import 'package:material_ui/material_ui.dart';

import 'core/theme.dart';
import 'features/usage/usage_screen.dart';

class ClaudeUsageApp extends StatelessWidget {
  const ClaudeUsageApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Uso Claude',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        brightness: Brightness.dark,
        scaffoldBackgroundColor: AppColors.bg,
        colorScheme: const ColorScheme.dark(
          primary: AppColors.coral,
          onPrimary: Color(0xFF1B0E09),
          secondary: AppColors.coralLight,
          surface: AppColors.surface,
          onSurface: AppColors.cream,
        ),
        splashFactory: InkRipple.splashFactory,
        highlightColor: Colors.transparent,
        splashColor: AppColors.coral.withValues(alpha: 0.12),
      ),
      home: const UsageScreen(),
    );
  }
}
