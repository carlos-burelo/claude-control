import 'dart:async';
import 'dart:convert';

import 'package:material_ui/material_ui.dart';

import '../../core/models.dart';
import '../../core/platform_bridge.dart';
import '../../core/theme.dart';
import '../../core/usage_cache.dart';

const int _staleAfterMinutes = 45;
const Duration _tickInterval = Duration(seconds: 10);
const Duration _activeRefreshInterval = Duration(seconds: 45);
const Duration _idleRefreshInterval = Duration(seconds: 20);
const Duration _replyTimeout = Duration(seconds: 9);

/// Estado y sincronización de la pantalla de consumo.
class UsageController extends ChangeNotifier {
  UsageController({UsageCacheStore? cache})
    : _cache = cache ?? UsageCacheStore();

  final UsageCacheStore _cache;
  StreamSubscription<String>? _wearSub;
  Timer? _ticker;
  Timer? _pendingTimer;
  Timer? _flashTimer;

  UsageData? data;
  bool booted = false;
  bool loading = true;
  bool offline = false;
  bool needsReauth = false;
  String? phoneMessage;
  String? lastError;
  String? flashText;
  Color? flashColor;

  bool _active = true;
  bool _requesting = false;
  bool _pendingUserRefresh = false;
  bool _disposed = false;
  DateTime _lastRequestAt = DateTime.fromMillisecondsSinceEpoch(0);

  bool get requiresPhone => booted && !loading && data == null;

  bool isStaleByAgeAt(DateTime now) {
    final current = data;
    if (current == null) return false;
    return now.difference(current.updatedAt).inMinutes >= _staleAfterMinutes;
  }

  bool isOfflineAt(DateTime now) =>
      offline || (data?.stale ?? false) || isStaleByAgeAt(now);

  Future<void> start() async {
    _wearSub = PlatformBridge.wearData.listen(_onPayload);
    final cached = await _cache.load();
    if (_disposed) return;
    if (cached != null) {
      data = cached;
      offline = true;
      lastError = 'stale';
      loading = false;
    }
    booted = true;
    notifyListeners();

    final payload = await PlatformBridge.getLatestWearPayload();
    if (payload != null && !_disposed) _onPayload(payload);
    if (_disposed) return;
    if (data == null) {
      loading = false;
      notifyListeners();
    }
    _ticker = Timer.periodic(_tickInterval, (_) => _onTick());
    unawaited(requestSync());
  }

  void setActive(bool active) {
    _active = active;
    if (!active) return;
    notifyListeners();
    if (DateTime.now().difference(_lastRequestAt).inSeconds >= 5) {
      unawaited(requestSync());
    }
  }

  void _onTick() {
    if (_disposed || !_active) return;
    notifyListeners();
    if (_requesting) return;

    final now = DateTime.now();
    final since = now.difference(_lastRequestAt).inSeconds;
    if (data != null) {
      if (since >= _activeRefreshInterval.inSeconds ||
          (_hasExpiredWindow(now) && since >= 5)) {
        unawaited(requestSync());
      }
    } else if (booted && !loading && since >= _idleRefreshInterval.inSeconds) {
      unawaited(requestSync());
    }
  }

  bool _hasExpiredWindow(DateTime now) {
    final current = data;
    if (current == null) return false;
    bool expired(UsageWindow window) =>
        window.percent > 0 &&
        window.resetsAt != null &&
        !window.resetsAt!.isAfter(now);
    return expired(current.session) || expired(current.weekly);
  }

  /// Pide al teléfono una sincronización mediante `/request_usage`.
  Future<void> requestSync({bool userInitiated = false}) async {
    if (_requesting || _disposed) return;
    _requesting = true;
    _lastRequestAt = DateTime.now();
    if (userInitiated) {
      _pendingUserRefresh = true;
      _pendingTimer?.cancel();
      _pendingTimer = Timer(_replyTimeout, () {
        if (_disposed || !_pendingUserRefresh) return;
        _pendingUserRefresh = false;
        if (data != null) {
          _flash('El teléfono no responde', AppColors.amber);
        } else {
          phoneMessage =
              'El teléfono no responde. Abre Uso Claude en el teléfono.';
          offline = true;
          lastError = 'timeout';
          notifyListeners();
        }
      });
    }

    bool sent;
    try {
      sent = await PlatformBridge.requestPhoneSync();
    } catch (_) {
      sent = false;
    }
    _requesting = false;
    if (_disposed || sent) return;

    if (userInitiated) {
      _pendingUserRefresh = false;
      _pendingTimer?.cancel();
      if (data != null) {
        _flash('Sin conexión con el teléfono', AppColors.amber);
      } else {
        phoneMessage = 'Sin conexión con el teléfono.';
        offline = true;
        lastError = 'no_phone';
        notifyListeners();
      }
    } else if (!offline) {
      offline = true;
      lastError = 'no_phone';
      notifyListeners();
    }
  }

  void _onPayload(String payload) {
    if (_disposed) return;
    Map<String, dynamic>? decoded;
    try {
      final json = jsonDecode(payload);
      if (json is Map<String, dynamic>) decoded = json;
    } catch (_) {
      return;
    }
    final message = decoded;
    if (message == null) return;

    if (message['ok'] != true) {
      _handleErrorPayload(message);
      return;
    }

    final fresh = UsageData.fromJson(message);
    data = fresh;
    loading = false;
    booted = true;
    offline = false;
    lastError = null;
    needsReauth = false;
    phoneMessage = null;
    unawaited(_cache.save(fresh));
    if (_pendingUserRefresh) {
      _pendingUserRefresh = false;
      _pendingTimer?.cancel();
      _flash('Al día', AppColors.mint);
    } else {
      notifyListeners();
    }
  }

  void _handleErrorPayload(Map<String, dynamic> message) {
    final code = message['code'] as String? ?? 'error';
    final detail = message['message'] as String?;
    if (code == 'no_session' || code == 'reauth_required') {
      unawaited(_cache.clear());
      _pendingTimer?.cancel();
      _pendingUserRefresh = false;
      data = null;
      loading = false;
      booted = true;
      offline = true;
      lastError = code;
      needsReauth = code == 'reauth_required';
      phoneMessage = detail;
      notifyListeners();
      return;
    }
    offline = true;
    lastError = code;
    if (data == null) phoneMessage = detail ?? _shortError(code);
    if (data != null && _pendingUserRefresh) {
      _pendingUserRefresh = false;
      _pendingTimer?.cancel();
      _flash(_shortError(code), AppColors.amber);
    } else {
      notifyListeners();
    }
  }

  void _flash(String text, Color color) {
    _flashTimer?.cancel();
    flashText = text;
    flashColor = color;
    notifyListeners();
    _flashTimer = Timer(const Duration(milliseconds: 2600), () {
      if (_disposed) return;
      flashText = null;
      flashColor = null;
      notifyListeners();
    });
  }

  String _shortError(String? code) => switch (code) {
    'no_phone' => 'Sin conexión con el teléfono',
    'network' || 'timeout' => 'Sin conexión a internet',
    'rate_limited' => 'Espera un momento',
    'reauth_required' || 'no_session' => 'Inicia sesión en el teléfono',
    'bad_response' || 'upstream_error' => 'Claude no respondió bien',
    _ => 'No se pudo actualizar',
  };

  @override
  void dispose() {
    _disposed = true;
    _wearSub?.cancel();
    _ticker?.cancel();
    _pendingTimer?.cancel();
    _flashTimer?.cancel();
    super.dispose();
  }
}
