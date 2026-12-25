import 'package:audio_service/audio_service.dart';
import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'core/api_client.dart';
import 'core/auth_state.dart';
import 'core/glass_widgets.dart';
import 'core/theme.dart';
import 'features/auth/auth_screen.dart';
import 'features/home/home_screen.dart';
import 'services/audio_player_handler.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  final apiClient = ApiClient();
  final audioHandler = await AudioService.init<AudiobookPlayerHandler>(
    builder: AudiobookPlayerHandler.new,
    config: const AudioServiceConfig(
      androidNotificationChannelId: 'com.yourapp.audiobook.channel.audio',
      androidNotificationChannelName: 'Aurelia Playback',
      androidNotificationOngoing: true,
    ),
  );

  // Sync playback position to backend for cross-device auto-resume.
  audioHandler.onProgressSync = ({
    required bookId,
    required chapterId,
    required position,
    required duration,
    required completed,
  }) async {
    try {
      await apiClient.syncProgress(
        bookId: bookId,
        chapterId: chapterId,
        positionSeconds: position.inSeconds,
        durationSeconds: duration.inSeconds,
        completed: completed,
      );
    } catch (_) {
      // Ignore transient offline sync errors; next tick retries automatically.
    }
  };

  final authState = AuthState(apiClient);
  await authState.restoreSession();

  runApp(
    MultiProvider(
      providers: [
        Provider<ApiClient>.value(value: apiClient),
        Provider<AudiobookPlayerHandler>.value(value: audioHandler),
        ChangeNotifierProvider<AuthState>.value(value: authState),
      ],
      child: const AudiobookApp(),
    ),
  );
}

class AudiobookApp extends StatelessWidget {
  const AudiobookApp({super.key});

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthState>();

    return MaterialApp(
      title: 'Aurelia',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.darkTheme,
      home: !auth.isInitialized
          ? const Scaffold(
              body: LiquidGlassBackground(
                child: Center(
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      AureliaLogoMark(size: 88, borderRadius: 24),
                      SizedBox(height: 16),
                      Text(
                        'Aurelia',
                        style: TextStyle(
                          fontSize: 26,
                          fontWeight: FontWeight.w800,
                          color: Colors.white,
                          letterSpacing: -0.4,
                        ),
                      ),
                      SizedBox(height: 20),
                      CircularProgressIndicator(),
                    ],
                  ),
                ),
              ),
            )
          : (auth.isAuthenticated ? const HomeScreen() : const AuthScreen()),
    );
  }
}
