import 'package:claude_usage/core/formatters.dart';
import 'package:claude_usage/core/models.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('formatCountdown', () {
    final now = DateTime.utc(2026, 12, 20, 20, 0, 0);

    test('días y horas', () {
      expect(
        formatCountdown(DateTime.utc(2026, 12, 23, 19, 0, 0), now: now),
        '2 d 23 h',
      );
    });

    test('horas y minutos', () {
      expect(
        formatCountdown(DateTime.utc(2026, 12, 21, 0, 12, 0), now: now),
        '4 h 12 min',
      );
    });

    test('solo minutos', () {
      expect(
        formatCountdown(DateTime.utc(2026, 12, 20, 20, 45, 20), now: now),
        '46 min',
      );
    });

    test('redondea hacia arriba para no mostrar 0 min', () {
      expect(
        formatCountdown(DateTime.utc(2026, 12, 20, 20, 0, 5), now: now),
        '1 min',
      );
    });

    test('ya vencido', () {
      expect(
        formatCountdown(DateTime.utc(2026, 12, 20, 19, 59, 0), now: now),
        'un momento',
      );
    });

    test('sin fecha', () {
      expect(formatCountdown(null, now: now), '');
    });
  });

  group('formatAgo', () {
    final now = DateTime.utc(2026, 12, 20, 20, 0, 0);

    test('segundos, minutos, horas y días', () {
      expect(
        formatAgo(now.subtract(const Duration(seconds: 4)), now: now),
        'ahora',
      );
      expect(
        formatAgo(now.subtract(const Duration(seconds: 35)), now: now),
        'hace 35 s',
      );
      expect(
        formatAgo(now.subtract(const Duration(minutes: 7)), now: now),
        'hace 7 min',
      );
      expect(
        formatAgo(now.subtract(const Duration(hours: 3)), now: now),
        'hace 3 h',
      );
      expect(
        formatAgo(now.subtract(const Duration(days: 2)), now: now),
        'hace 2 d',
      );
    });

    test('fechas futuras se muestran como ahora', () {
      expect(formatAgo(now.add(const Duration(minutes: 2)), now: now), 'ahora');
    });
  });

  test('formatShortDate en español', () {
    expect(formatShortDate(DateTime(2027, 1, 18, 12)), '18 ene 2027');
    expect(formatShortDate(DateTime(2026, 12, 3, 12)), '3 dic 2026');
  });

  group('UsageData', () {
    final payload = <String, dynamic>{
      'v': 1,
      'ok': true,
      'updatedAt': '2026-12-20T20:58:02.324209Z',
      'stale': false,
      'subscriptionType': 'pro',
      'renewableUntil': 1799045958456,
      'session': {
        'percent': 0,
        'percentPrecise': 0.0,
        'resetsAt': null,
        'active': false,
      },
      'weekly': {
        'percent': 57,
        'percentPrecise': 56.7,
        'resetsAt': '2026-12-23T20:00:00+00:00',
        'active': true,
      },
      'breakdown': [
        {
          'key': 'claude_code',
          'name': 'Claude Code',
          'percent': 57,
          'share': 100,
        },
        {'key': 'chat', 'name': 'Chats', 'percent': 0, 'share': 0},
        {'key': 'other', 'name': 'Other', 'percent': 0, 'share': 0},
      ],
      'thresholds': {'showFrom': 70, 'warning': 75, 'critical': 90},
    };

    test('parsea el resumen que envía el teléfono', () {
      final data = UsageData.fromJson(payload);
      expect(data.planLabel, 'Pro');
      expect(data.session.active, isFalse);
      expect(data.weekly.percent, 57);
      expect(data.weekly.resetsAt, DateTime.utc(2026, 12, 23, 20));
      expect(data.breakdown.map((b) => b.label), [
        'Claude Code',
        'Chats',
        'Otros',
      ]);
      expect(data.renewableUntil, 1799045958456);
      expect(data.renewableUntilDate, isNotNull);
      expect(data.levelFor(57), UsageLevel.normal);
      expect(data.levelFor(75), UsageLevel.warning);
      expect(data.levelFor(90), UsageLevel.critical);
      expect(data.raw['ok'], isTrue);
    });

    test('tolera campos ausentes', () {
      final data = UsageData.fromJson({'ok': true});
      expect(data.session.percent, 0);
      expect(data.weekly.percent, 0);
      expect(data.breakdown, isEmpty);
      expect(data.planLabel, 'Claude');
      expect(data.renewableUntil, 0);
      expect(data.renewableUntilDate, isNull);
    });
  });

  test('sessionFooter distingue sesión inactiva de activa', () {
    expect(
      sessionFooter(
        const UsageWindow(
          percent: 0,
          percentPrecise: 0,
          resetsAt: null,
          active: false,
        ),
      ),
      'Se activa al usar Claude',
    );
    expect(
      sessionFooter(
        UsageWindow(
          percent: 12,
          percentPrecise: 12,
          resetsAt: DateTime.now().add(const Duration(hours: 2, minutes: 5)),
          active: true,
        ),
      ),
      startsWith('Reinicia en '),
    );
  });

  test('weeklyFooter sin consumo', () {
    expect(
      weeklyFooter(
        const UsageWindow(
          percent: 0,
          percentPrecise: 0,
          resetsAt: null,
          active: false,
        ),
      ),
      'Sin consumo esta semana',
    );
  });
}
