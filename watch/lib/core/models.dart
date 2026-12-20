enum UsageLevel { normal, warning, critical }

int _toInt(dynamic value) {
  if (value is num) return value.round();
  return int.tryParse('$value') ?? 0;
}

double _toDouble(dynamic value) {
  if (value is num) return value.toDouble();
  return double.tryParse('$value') ?? 0;
}

DateTime? _toDate(dynamic value) {
  if (value is String && value.isNotEmpty) return DateTime.tryParse(value);
  return null;
}

class UsageWindow {
  const UsageWindow({
    required this.percent,
    required this.percentPrecise,
    required this.resetsAt,
    required this.active,
  });

  final int percent;
  final double percentPrecise;
  final DateTime? resetsAt;
  final bool active;

  factory UsageWindow.fromJson(dynamic json) {
    if (json is! Map) {
      return const UsageWindow(
        percent: 0,
        percentPrecise: 0,
        resetsAt: null,
        active: false,
      );
    }
    return UsageWindow(
      percent: _toInt(json['percent']),
      percentPrecise: _toDouble(json['percentPrecise'] ?? json['percent']),
      resetsAt: _toDate(json['resetsAt']),
      active: json['active'] == true,
    );
  }
}

class BreakdownItem {
  const BreakdownItem({
    required this.key,
    required this.name,
    required this.percent,
    required this.share,
  });

  final String key;
  final String name;
  final int percent;
  final int share;

  factory BreakdownItem.fromJson(Map<String, dynamic> json) => BreakdownItem(
    key: '${json['key'] ?? ''}',
    name: '${json['name'] ?? ''}',
    percent: _toInt(json['percent']),
    share: _toInt(json['share']),
  );

  String get label => switch (key) {
    'claude_code' => 'Claude Code',
    'chat' || 'chats' => 'Chats',
    'cowork' => 'Cowork',
    'other' => 'Otros',
    _ => name.isEmpty ? key : name,
  };
}

/// Resumen de consumo que envía la app del teléfono por Wear Data Layer.
class UsageData {
  const UsageData({
    required this.updatedAt,
    required this.stale,
    required this.subscriptionType,
    required this.renewableUntil,
    required this.session,
    required this.weekly,
    required this.breakdown,
    required this.warningAt,
    required this.criticalAt,
    required this.raw,
  });

  final DateTime updatedAt;
  final bool stale;
  final String? subscriptionType;
  final int renewableUntil;
  final UsageWindow session;
  final UsageWindow weekly;
  final List<BreakdownItem> breakdown;
  final int warningAt;
  final int criticalAt;

  /// JSON original recibido del teléfono; se guarda en la caché local.
  final Map<String, dynamic> raw;

  factory UsageData.fromJson(Map<String, dynamic> json) {
    final thresholds = json['thresholds'] is Map
        ? json['thresholds'] as Map
        : const {};
    final breakdown = <BreakdownItem>[];
    if (json['breakdown'] is List) {
      for (final item in json['breakdown'] as List) {
        if (item is Map) {
          breakdown.add(
            BreakdownItem.fromJson(Map<String, dynamic>.from(item)),
          );
        }
      }
    }
    return UsageData(
      updatedAt: _toDate(json['updatedAt']) ?? DateTime.now().toUtc(),
      stale: json['stale'] == true,
      subscriptionType: json['subscriptionType'] as String?,
      renewableUntil: _toInt(json['renewableUntil'] ?? 0),
      session: UsageWindow.fromJson(json['session']),
      weekly: UsageWindow.fromJson(json['weekly']),
      breakdown: breakdown,
      warningAt: _toInt(thresholds['warning'] ?? 75),
      criticalAt: _toInt(thresholds['critical'] ?? 90),
      raw: json,
    );
  }

  UsageLevel levelFor(int percent) {
    if (percent >= criticalAt) return UsageLevel.critical;
    if (percent >= warningAt) return UsageLevel.warning;
    return UsageLevel.normal;
  }

  DateTime? get renewableUntilDate => renewableUntil > 0
      ? DateTime.fromMillisecondsSinceEpoch(renewableUntil)
      : null;

  String get planLabel => planName(subscriptionType);
}

String planName(String? subscriptionType) {
  final type = (subscriptionType ?? '').trim();
  return switch (type.toLowerCase()) {
    'pro' => 'Pro',
    'max' => 'Max',
    'team' => 'Team',
    'enterprise' => 'Enterprise',
    'free' => 'Free',
    '' => 'Claude',
    _ => type[0].toUpperCase() + type.substring(1),
  };
}
