import 'dart:convert';

import 'package:shared_preferences/shared_preferences.dart';

import 'models.dart';

/// Caché local de la última respuesta válida del teléfono.
class UsageCacheStore {
  static const _keyUsage = 'cached_usage';

  Future<UsageData?> load() async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getString(_keyUsage);
    if (raw == null || raw.isEmpty) return null;
    try {
      final decoded = jsonDecode(raw);
      if (decoded is! Map<String, dynamic>) return null;
      return UsageData.fromJson(decoded);
    } catch (_) {
      return null;
    }
  }

  Future<void> save(UsageData data) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_keyUsage, jsonEncode(data.raw));
  }

  Future<void> clear() async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.remove(_keyUsage);
    await prefs.remove('cached_at');
  }
}
