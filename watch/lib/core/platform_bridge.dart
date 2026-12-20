import 'dart:async';

import 'package:flutter/services.dart';

/// Canal con Android (MainActivity.kt): eventos del bisel giratorio y Wear Data Layer.
abstract final class PlatformBridge {
  static const MethodChannel _channel = MethodChannel(
    'claude_control/platform',
  );
  static final StreamController<double> _rotary =
      StreamController<double>.broadcast();
  static final StreamController<String> _wearData =
      StreamController<String>.broadcast();
  static bool _initialized = false;

  static void init() {
    if (_initialized) return;
    _initialized = true;
    _channel.setMethodCallHandler((call) async {
      switch (call.method) {
        case 'onRotary':
          final delta = call.arguments;
          if (delta is num) _rotary.add(delta.toDouble());
        case 'onWearData':
          final payload = call.arguments;
          if (payload is String) _wearData.add(payload);
      }
      return null;
    });
  }

  /// Giro del bisel: positivo en sentido horario, negativo en antihorario.
  static Stream<double> get rotary => _rotary.stream;

  /// Payloads JSON publicados por el teléfono en `/claude_usage`.
  static Stream<String> get wearData => _wearData.stream;

  static Future<String?> getLatestWearPayload() async {
    try {
      return await _channel.invokeMethod<String>('getLatestWearPayload');
    } catch (_) {
      return null;
    }
  }

  /// Envía `/request_usage` al teléfono; devuelve true si hay un nodo conectado.
  static Future<bool> requestPhoneSync() async {
    try {
      return await _channel.invokeMethod<bool>('requestPhoneSync') ?? false;
    } catch (_) {
      return false;
    }
  }
}
