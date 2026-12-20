import 'models.dart';

/// Cuenta atrás compacta: "2 d 23 h", "4 h 12 min", "45 min".
String formatCountdown(DateTime? resetsAt, {DateTime? now}) {
  if (resetsAt == null) return '';
  final diff = resetsAt.difference(now ?? DateTime.now());
  if (diff.inSeconds <= 0) return 'un momento';
  final totalMinutes = (diff.inSeconds / 60).ceil();
  final days = totalMinutes ~/ (24 * 60);
  final hours = (totalMinutes % (24 * 60)) ~/ 60;
  final minutes = totalMinutes % 60;
  if (days > 0) return hours > 0 ? '$days d $hours h' : '$days d';
  if (hours > 0) {
    if (hours >= 12 || minutes == 0) return '$hours h';
    return '$hours h $minutes min';
  }
  return '$minutes min';
}

/// Tiempo transcurrido: "ahora", "hace 12 s", "hace 3 min", "hace 2 h", "hace 4 d".
String formatAgo(DateTime time, {DateTime? now}) {
  final diff = (now ?? DateTime.now()).difference(time);
  if (diff.inSeconds < 10) return 'ahora';
  if (diff.inSeconds < 60) return 'hace ${diff.inSeconds} s';
  if (diff.inMinutes < 60) return 'hace ${diff.inMinutes} min';
  if (diff.inHours < 24) return 'hace ${diff.inHours} h';
  return 'hace ${diff.inDays} d';
}

const List<String> _shortMonths = [
  'ene',
  'feb',
  'mar',
  'abr',
  'may',
  'jun',
  'jul',
  'ago',
  'sep',
  'oct',
  'nov',
  'dic',
];

/// Fecha corta: "18 ene 2027".
String formatShortDate(DateTime date) {
  final local = date.toLocal();
  return '${local.day} ${_shortMonths[local.month - 1]} ${local.year}';
}

String usageSublabel(int percent) {
  if (percent >= 100) return 'límite alcanzado';
  return percent <= 0 ? 'sin uso' : 'usado';
}

String sessionFooter(UsageWindow session, {DateTime? now}) {
  if (session.resetsAt != null) {
    final remaining = formatCountdown(session.resetsAt, now: now);
    return remaining == 'un momento'
        ? 'Reiniciando…'
        : 'Reinicia en $remaining';
  }
  if (session.active || session.percent > 0) return 'Sin límite activo';
  return 'Se activa al usar Claude';
}

String weeklyFooter(UsageWindow weekly, {DateTime? now}) {
  if (weekly.resetsAt != null) {
    final remaining = formatCountdown(weekly.resetsAt, now: now);
    return remaining == 'un momento'
        ? 'Reiniciando…'
        : 'Reinicia en $remaining';
  }
  if (weekly.percent <= 0) return 'Sin consumo esta semana';
  return 'Sin fecha de reinicio';
}
