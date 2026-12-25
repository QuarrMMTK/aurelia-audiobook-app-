class AppConstants {
  AppConstants._();

  /// Override at build/run time with:
  /// flutter run --dart-define=API_BASE_URL=http://localhost:8080/api/v1
  /// Defaults to Android emulator host loopback (10.0.2.2).
  static const String apiBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://10.0.2.2:8080/api/v1',
  );

  /// Resolves relative media URLs returned by the backend (e.g. `/api/v1/covers/...`)
  /// against the API server origin while leaving absolute `http(s)://` URLs unchanged.
  static String? resolveMediaUrl(String? url) {
    if (url == null || url.isEmpty) return null;
    if (url.startsWith('http://') || url.startsWith('https://')) return url;
    final apiUri = Uri.parse(apiBaseUrl);
    final origin = Uri(
      scheme: apiUri.scheme,
      host: apiUri.host,
      port: apiUri.hasPort ? apiUri.port : null,
    );
    return origin.resolve(url).toString();
  }

  static const String tokenStorageKey = 'audiobook_jwt_token';
  static const Duration rewindStep = Duration(seconds: 15);
  static const Duration forwardStep = Duration(seconds: 30);
  static const List<double> playbackSpeeds = [0.75, 1.0, 1.25, 1.5, 2.0];
  static const List<Duration> sleepTimerPresets = [
    Duration(minutes: 15),
    Duration(minutes: 30),
    Duration(minutes: 45),
    Duration(minutes: 60),
  ];
}

String formatDuration(Duration d) {
  final totalSeconds = d.inSeconds.clamp(0, 1 << 30);
  final hours = totalSeconds ~/ 3600;
  final minutes = (totalSeconds % 3600) ~/ 60;
  final seconds = totalSeconds % 60;
  if (hours > 0) {
    return '$hours:${minutes.toString().padLeft(2, '0')}:${seconds.toString().padLeft(2, '0')}';
  }
  return '${minutes.toString().padLeft(2, '0')}:${seconds.toString().padLeft(2, '0')}';
}
