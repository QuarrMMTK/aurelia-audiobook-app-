import 'dart:async';
import 'package:audio_service/audio_service.dart';
import 'package:flutter/foundation.dart';
import 'package:just_audio/just_audio.dart';
import '../core/constants.dart';

typedef ProgressSyncCallback = Future<void> Function({
  required String bookId,
  required String chapterId,
  required Duration position,
  required Duration duration,
  required bool completed,
});

/// Background-capable audio handler built on just_audio + audio_service.
/// Supports -15s / +30s skip, playback speed, sleep timer, and periodic progress sync.
class AudiobookPlayerHandler extends BaseAudioHandler
    with QueueHandler, SeekHandler {
  final AudioPlayer _player = AudioPlayer();
  final ValueNotifier<Duration?> sleepRemaining = ValueNotifier<Duration?>(null);
  final ValueNotifier<double> playbackSpeed = ValueNotifier<double>(1.0);
  final ValueNotifier<String?> activeBookId = ValueNotifier<String?>(null);
  final ValueNotifier<String?> activeChapterId = ValueNotifier<String?>(null);

  Timer? _sleepTimer;
  Timer? _syncTimer;
  ProgressSyncCallback? onProgressSync;

  AudiobookPlayerHandler() {
    _player.playbackEventStream.listen(_broadcastState);
    _player.processingStateStream.listen((state) {
      if (state == ProcessingState.completed) {
        unawaited(_syncCurrentProgress(completed: true));
      }
    });
  }

  AudioPlayer get player => _player;

  Stream<Duration> get positionStream => _player.positionStream;
  Stream<Duration?> get durationStream => _player.durationStream;
  Stream<bool> get playingStream => _player.playingStream;

  Future<void> loadAndPlay({
    required String bookId,
    required String chapterId,
    required String title,
    required String albumTitle,
    required String author,
    required String streamUrl,
    String? coverUrl,
    Duration duration = Duration.zero,
    Duration initialPosition = Duration.zero,
  }) async {
    activeBookId.value = bookId;
    activeChapterId.value = chapterId;

    mediaItem.add(
      MediaItem(
        id: chapterId,
        album: albumTitle,
        title: title,
        artist: author,
        duration: duration == Duration.zero ? null : duration,
        artUri: coverUrl != null ? Uri.tryParse(coverUrl) : null,
      ),
    );

    await _player.setUrl(streamUrl, initialPosition: initialPosition);
    await _player.setSpeed(playbackSpeed.value);
    _startSyncLoop();
    await _player.play();
  }

  @override
  Future<void> play() async {
    _startSyncLoop();
    await _player.play();
  }

  @override
  Future<void> pause() async {
    await _player.pause();
    await _syncCurrentProgress(completed: false);
  }

  @override
  Future<void> stop() async {
    _syncTimer?.cancel();
    cancelSleepTimer();
    await _syncCurrentProgress(completed: false);
    await _player.stop();
    await super.stop();
  }

  @override
  Future<void> seek(Duration position) async {
    final maxDur = _player.duration ?? position;
    final clamped = position < Duration.zero
        ? Duration.zero
        : (position > maxDur ? maxDur : position);
    await _player.seek(clamped);
  }

  @override
  Future<void> rewind() => seek(_player.position - AppConstants.rewindStep);

  @override
  Future<void> fastForward() => seek(_player.position + AppConstants.forwardStep);

  @override
  Future<void> setSpeed(double speed) async {
    playbackSpeed.value = speed;
    await _player.setSpeed(speed);
    _broadcastState(_player.playbackEvent);
  }

  void startSleepTimer(Duration? duration) {
    _sleepTimer?.cancel();
    if (duration == null) {
      sleepRemaining.value = null;
      return;
    }
    sleepRemaining.value = duration;
    _sleepTimer = Timer.periodic(const Duration(seconds: 1), (timer) {
      final current = sleepRemaining.value;
      if (current == null || current.inSeconds <= 1) {
        timer.cancel();
        sleepRemaining.value = null;
        unawaited(pause());
      } else {
        sleepRemaining.value = current - const Duration(seconds: 1);
      }
    });
  }

  void cancelSleepTimer() {
    _sleepTimer?.cancel();
    sleepRemaining.value = null;
  }

  void _startSyncLoop() {
    _syncTimer?.cancel();
    _syncTimer = Timer.periodic(const Duration(seconds: 10), (_) {
      if (_player.playing) {
        unawaited(_syncCurrentProgress(completed: false));
      }
    });
  }

  Future<void> _syncCurrentProgress({required bool completed}) async {
    final cb = onProgressSync;
    final bookId = activeBookId.value;
    final chapterId = activeChapterId.value;
    if (cb == null || bookId == null || chapterId == null) return;
    await cb(
      bookId: bookId,
      chapterId: chapterId,
      position: _player.position,
      duration: _player.duration ?? Duration.zero,
      completed: completed,
    );
  }

  void _broadcastState(PlaybackEvent event) {
    final playing = _player.playing;
    playbackState.add(
      playbackState.value.copyWith(
        controls: [
          MediaControl.rewind,
          playing ? MediaControl.pause : MediaControl.play,
          MediaControl.fastForward,
          MediaControl.stop,
        ],
        systemActions: const {
          MediaAction.seek,
          MediaAction.rewind,
          MediaAction.fastForward,
        },
        androidCompactActionIndices: const [0, 1, 2],
        processingState: switch (_player.processingState) {
          ProcessingState.idle => AudioProcessingState.idle,
          ProcessingState.loading => AudioProcessingState.loading,
          ProcessingState.buffering => AudioProcessingState.buffering,
          ProcessingState.ready => AudioProcessingState.ready,
          ProcessingState.completed => AudioProcessingState.completed,
        },
        playing: playing,
        updatePosition: _player.position,
        bufferedPosition: _player.bufferedPosition,
        speed: _player.speed,
      ),
    );
  }
}
