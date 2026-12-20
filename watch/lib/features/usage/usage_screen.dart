import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/formatters.dart';
import '../../core/models.dart';
import '../../core/platform_bridge.dart';
import '../../core/theme.dart';
import '../../widgets/brand.dart';
import '../../widgets/usage_pages.dart';
import '../../widgets/usage_ring.dart';
import '../account/account_screen.dart';
import 'usage_controller.dart';
import 'widgets/phone_required_view.dart';

const double _ringLeft = 101.6 - kRingBox / 2;
const double _ringTop = 98.5 - kRingBox / 2;

/// Pantalla principal: tres páginas (Sesión, Semanal, Desglose) que se
/// recorren con el bisel giratorio o deslizando el dedo.
class UsageScreen extends StatefulWidget {
  const UsageScreen({super.key, this.controller});

  final UsageController? controller;

  @override
  State<UsageScreen> createState() => _UsageScreenState();
}

class _UsageScreenState extends State<UsageScreen> with WidgetsBindingObserver {
  static const int _pageCount = 3;

  late final UsageController _controller;
  late final bool _ownsController;
  final PageController _pageController = PageController();

  StreamSubscription<double>? _rotarySub;
  int _page = 0;
  bool _initialPageChosen = false;
  double _rotaryAccum = 0;
  int _rotaryTarget = 0;
  DateTime _lastRotaryNav = DateTime.fromMillisecondsSinceEpoch(0);

  @override
  void initState() {
    super.initState();
    _ownsController = widget.controller == null;
    _controller = widget.controller ?? UsageController();
    _controller.addListener(_onControllerChanged);
    WidgetsBinding.instance.addObserver(this);
    _rotarySub = PlatformBridge.rotary.listen(_onRotary);
    unawaited(_controller.start());
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _rotarySub?.cancel();
    _controller.removeListener(_onControllerChanged);
    if (_ownsController) _controller.dispose();
    _pageController.dispose();
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    _controller.setActive(state == AppLifecycleState.resumed);
  }

  void _onControllerChanged() {
    if (!mounted) return;
    final data = _controller.data;
    if (data == null) {
      if (_initialPageChosen) {
        _initialPageChosen = false;
        _page = 0;
        _rotaryTarget = 0;
        if (_pageController.hasClients) _pageController.jumpToPage(0);
      }
    } else if (!_initialPageChosen) {
      _initialPageChosen = true;
      // Si la sesión de 5 h está inactiva, abrimos directamente en Semanal.
      final target = (!data.session.active && data.weekly.active) ? 1 : 0;
      if (target != 0) {
        WidgetsBinding.instance.addPostFrameCallback((_) {
          if (!mounted || !_pageController.hasClients) return;
          _rotaryTarget = target;
          _pageController.jumpToPage(target);
        });
      }
    }
    setState(() {});
  }

  void _onRotary(double delta) {
    if (!mounted || _controller.data == null) return;
    final route = ModalRoute.of(context);
    if (route != null && !route.isCurrent) return;

    final now = DateTime.now();
    if (now.difference(_lastRotaryNav).inMilliseconds < 90) {
      _rotaryAccum = 0;
      return;
    }
    _rotaryAccum += delta;
    if (_rotaryAccum.abs() < 0.5) return;

    final step = _rotaryAccum > 0 ? 1 : -1;
    _rotaryAccum = 0;
    final target = (_rotaryTarget + step).clamp(0, _pageCount - 1);
    _lastRotaryNav = now;
    HapticFeedback.selectionClick();
    if (target == _rotaryTarget) return;
    _rotaryTarget = target;
    if (_pageController.hasClients) {
      _pageController.animateToPage(
        target,
        duration: const Duration(milliseconds: 240),
        curve: Curves.easeOutCubic,
      );
    }
  }

  /// En Wear OS, deslizar desde el borde izquierdo es «atrás»: si no estamos
  /// en la primera página, vuelve a la anterior en lugar de cerrar la app.
  void _goToPreviousPage() {
    final target = (_page - 1).clamp(0, _pageCount - 1);
    if (target == _page) return;
    _rotaryTarget = target;
    if (_pageController.hasClients) {
      _pageController.animateToPage(
        target,
        duration: const Duration(milliseconds: 260),
        curve: Curves.easeOutCubic,
      );
    } else {
      setState(() => _page = target);
    }
  }

  Future<void> _openAccount() async {
    final offline = _controller.isOfflineAt(DateTime.now());
    await Navigator.of(context).push<bool>(
      PageRouteBuilder<bool>(
        pageBuilder: (context, animation, secondaryAnimation) =>
            AccountScreen(data: _controller.data, offline: offline),
        transitionsBuilder: (context, animation, secondaryAnimation, child) =>
            FadeTransition(opacity: animation, child: child),
        transitionDuration: const Duration(milliseconds: 220),
        reverseTransitionDuration: const Duration(milliseconds: 180),
      ),
    );
    if (!mounted) return;
    unawaited(_controller.requestSync());
  }

  @override
  Widget build(BuildContext context) {
    final controller = _controller;
    final data = controller.data;
    final canPop = data == null || _page == 0;
    return PopScope(
      canPop: canPop,
      onPopInvokedWithResult: (didPop, result) {
        if (!didPop) _goToPreviousPage();
      },
      child: AnnotatedRegion<SystemUiOverlayStyle>(
        value: const SystemUiOverlayStyle(
          statusBarColor: Colors.transparent,
          systemNavigationBarColor: Colors.transparent,
          statusBarIconBrightness: Brightness.light,
          systemNavigationBarIconBrightness: Brightness.light,
          systemStatusBarContrastEnforced: false,
          systemNavigationBarContrastEnforced: false,
        ),
        child: Scaffold(
          backgroundColor: AppColors.bg,
          body: controller.requiresPhone
              ? PhoneRequiredView(
                  needsReauth: controller.needsReauth,
                  message: controller.phoneMessage,
                  onRetry: () =>
                      unawaited(controller.requestSync(userInitiated: true)),
                )
              : LayoutBuilder(
                  builder: (context, constraints) {
                    final side = math.min(
                      constraints.maxWidth,
                      constraints.maxHeight,
                    );
                    final unit = side / 203.2;
                    final origin = Offset(
                      (constraints.maxWidth - side) / 2,
                      (constraints.maxHeight - side) / 2,
                    );
                    final now = DateTime.now();
                    final offline = controller.isOfflineAt(now);

                    return GestureDetector(
                      behavior: HitTestBehavior.opaque,
                      onTap: () => unawaited(
                        controller.requestSync(userInitiated: true),
                      ),
                      onLongPress: _openAccount,
                      child: Stack(
                        children: [
                          const Positioned.fill(child: BackgroundGlow()),
                          Positioned.fill(child: _buildContent(data, unit)),
                          Positioned(
                            left: origin.dx,
                            top: origin.dy + 14.2 * unit,
                            width: side,
                            child: IgnorePointer(
                              child: Center(
                                child: BrandHeader(
                                  unit: unit,
                                  plan: data?.planLabel,
                                  stale: offline && data != null,
                                ),
                              ),
                            ),
                          ),
                          Positioned(
                            left: origin.dx,
                            top: origin.dy + 166.5 * unit,
                            width: side,
                            height: 17 * unit,
                            child: IgnorePointer(
                              child: Center(
                                child: _buildFooter(
                                  controller,
                                  unit,
                                  offline,
                                  now,
                                ),
                              ),
                            ),
                          ),
                          if (data != null)
                            Positioned(
                              left: origin.dx,
                              top: origin.dy + 186.0 * unit,
                              width: side,
                              height: 9 * unit,
                              child: IgnorePointer(
                                child: Center(
                                  child: PageDots(
                                    count: _pageCount,
                                    index: _page,
                                    unit: unit,
                                  ),
                                ),
                              ),
                            ),
                        ],
                      ),
                    );
                  },
                ),
        ),
      ),
    );
  }

  Widget _buildContent(UsageData? data, double unit) {
    if (data == null) {
      return Stack(
        children: [
          Positioned(
            left: _ringLeft * unit,
            top: _ringTop * unit,
            width: kRingBox * unit,
            height: kRingBox * unit,
            child: LoadingRing(unit: unit),
          ),
        ],
      );
    }
    return PageView(
      controller: _pageController,
      physics: const PageScrollPhysics(parent: ClampingScrollPhysics()),
      onPageChanged: (index) => setState(() {
        _page = index;
        _rotaryTarget = index;
        _rotaryAccum = 0;
      }),
      children: [
        StatPage(
          unit: unit,
          label: 'SESIÓN · 5 H',
          window: data.session,
          level: data.levelFor(data.session.percent),
          sublabel: usageSublabel(data.session.percent),
        ),
        StatPage(
          unit: unit,
          label: 'SEMANAL',
          window: data.weekly,
          level: data.levelFor(data.weekly.percent),
          sublabel: usageSublabel(data.weekly.percent),
        ),
        BreakdownPage(unit: unit, data: data),
      ],
    );
  }

  Widget _buildFooter(
    UsageController controller,
    double unit,
    bool offline,
    DateTime now,
  ) {
    final data = controller.data;
    String text;
    Color color;
    double size = 11.3;

    if (controller.flashText != null) {
      text = controller.flashText!;
      color = controller.flashColor ?? AppColors.cream;
    } else if (data == null) {
      text = 'Sincronizando con tu teléfono…';
      color = AppColors.textMuted;
      size = 10.3;
    } else if (_page == 2) {
      final source = data.updatedAt.isAfter(now) ? now : data.updatedAt;
      final ago = formatAgo(source, now: now);
      if (controller.offline) {
        final error = controller.lastError;
        if (error == 'stale') {
          text = 'Datos de $ago';
        } else if (error == 'no_phone' ||
            error == 'timeout' ||
            error == 'network') {
          text = 'Sin conexión · $ago';
        } else {
          text = 'Sin actualizar · $ago';
        }
        color = AppColors.amber;
        size = 10.4;
      } else if (offline || data.stale) {
        text = 'Datos de $ago';
        color = AppColors.amber;
        size = 10.4;
      } else {
        text = 'Actualizado $ago';
        color = AppColors.textSecondary;
        size = 10.3;
      }
    } else if (_page == 0) {
      text = sessionFooter(data.session, now: now);
      color = AppColors.cream.withValues(alpha: 0.88);
    } else {
      text = weeklyFooter(data.weekly, now: now);
      color = AppColors.cream.withValues(alpha: 0.88);
    }

    return SizedBox(
      width: 126 * unit,
      child: FittedBox(
        fit: BoxFit.scaleDown,
        child: Text(
          text,
          maxLines: 1,
          style: TextStyle(
            fontSize: size * unit,
            fontWeight: FontWeight.w500,
            height: 1.1,
            letterSpacing: 0.1 * unit,
            color: color,
          ),
        ),
      ),
    );
  }
}
