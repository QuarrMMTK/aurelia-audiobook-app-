import 'dart:typed_data';
import 'package:dio/dio.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'constants.dart';
import 'models.dart';

class ApiClient {
  final Dio _dio;
  final FlutterSecureStorage _storage;
  String? _cachedToken;

  ApiClient({FlutterSecureStorage? storage})
      : _storage = storage ?? const FlutterSecureStorage(),
        _dio = Dio(
          BaseOptions(
            baseUrl: AppConstants.apiBaseUrl,
            connectTimeout: const Duration(seconds: 12),
            receiveTimeout: const Duration(seconds: 15),
            headers: {'Content-Type': 'application/json'},
          ),
        ) {
    _dio.interceptors.add(
      InterceptorsWrapper(
        onRequest: (options, handler) async {
          _cachedToken ??= await _storage.read(key: AppConstants.tokenStorageKey);
          if (_cachedToken != null && _cachedToken!.isNotEmpty) {
            options.headers['Authorization'] = 'Bearer $_cachedToken';
          }
          handler.next(options);
        },
        onError: (error, handler) {
          handler.next(error);
        },
      ),
    );
  }

  Future<void> saveToken(String token) async {
    _cachedToken = token;
    await _storage.write(key: AppConstants.tokenStorageKey, value: token);
  }

  Future<String?> readToken() async {
    _cachedToken ??= await _storage.read(key: AppConstants.tokenStorageKey);
    return _cachedToken;
  }

  Future<void> clearToken() async {
    _cachedToken = null;
    await _storage.delete(key: AppConstants.tokenStorageKey);
  }

  String extractError(Object error) {
    if (error is DioException) {
      final data = error.response?.data;
      if (data is Map<String, dynamic> && data['message'] is String) {
        return data['message'] as String;
      }
      return error.message ?? 'Network request failed';
    }
    return error.toString();
  }

  // Auth
  Future<(String, UserProfile)> login(String email, String password) async {
    final res = await _dio.post('/auth/login', data: {
      'email': email,
      'password': password,
    });
    final data = res.data['data'] as Map<String, dynamic>;
    final token = data['accessToken'] as String;
    final user = UserProfile.fromJson(data['user'] as Map<String, dynamic>);
    await saveToken(token);
    return (token, user);
  }

  Future<(String, UserProfile)> register(
    String email,
    String password,
    String displayName,
  ) async {
    final res = await _dio.post('/auth/register', data: {
      'email': email,
      'password': password,
      'displayName': displayName,
    });
    final data = res.data['data'] as Map<String, dynamic>;
    final token = data['accessToken'] as String;
    final user = UserProfile.fromJson(data['user'] as Map<String, dynamic>);
    await saveToken(token);
    return (token, user);
  }

  Future<UserProfile> getMe() async {
    final res = await _dio.get('/auth/me');
    return UserProfile.fromJson(res.data['data'] as Map<String, dynamic>);
  }

  // User Settings (Profile, Avatar, Password)
  Future<UserProfile> updateProfile({required String displayName}) async {
    final res = await _dio.patch('/users/me', data: {
      'displayName': displayName.trim(),
    });
    return UserProfile.fromJson(res.data['data'] as Map<String, dynamic>);
  }

  Future<void> changePassword({
    required String currentPassword,
    required String newPassword,
  }) async {
    await _dio.put('/users/me/password', data: {
      'currentPassword': currentPassword,
      'newPassword': newPassword,
    });
  }

  Future<UserProfile> uploadAvatar({
    required Uint8List bytes,
    required String filename,
    required String mimeType,
  }) async {
    final formData = FormData.fromMap({
      'file': MultipartFile.fromBytes(
        bytes,
        filename: filename,
        contentType: DioMediaType.parse(mimeType),
      ),
    });
    final res = await _dio.post(
      '/users/me/avatar',
      data: formData,
      options: Options(contentType: 'multipart/form-data'),
    );
    return UserProfile.fromJson(res.data['data'] as Map<String, dynamic>);
  }

  Future<UserProfile> removeAvatar() async {
    final res = await _dio.delete('/users/me/avatar');
    return UserProfile.fromJson(res.data['data'] as Map<String, dynamic>);
  }

  // Catalog
  Future<List<AudiobookSummary>> searchBooks({
    String? category,
    bool? vipOnly,
    String? releaseStatus,
    String? query,
    int page = 0,
    int size = 30,
  }) async {
    final params = <String, dynamic>{
      'page': page,
      'size': size,
    };
    if (category != null && category.trim().isNotEmpty) {
      params['category'] = category.trim();
    }
    if (vipOnly != null) {
      params['vipOnly'] = vipOnly;
    }
    if (releaseStatus != null && releaseStatus.trim().isNotEmpty) {
      params['releaseStatus'] = releaseStatus.trim().toUpperCase();
    }
    if (query != null && query.trim().isNotEmpty) {
      params['q'] = query.trim();
    }
    final res = await _dio.get('/books', queryParameters: params);
    final data = res.data['data'];
    final List<dynamic> items = data is Map<String, dynamic>
        ? (data['items'] as List<dynamic>? ?? const [])
        : const [];
    return items
        .map((e) => AudiobookSummary.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<AudiobookSummary>> getNewReleases() async {
    final res = await _dio.get('/books/new-releases');
    return (res.data['data'] as List<dynamic>)
        .map((e) => AudiobookSummary.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<AudiobookSummary>> getVipPicks() async {
    final res = await _dio.get('/books/vip-picks');
    return (res.data['data'] as List<dynamic>)
        .map((e) => AudiobookSummary.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<AudiobookDetail> getBookDetail(String bookId) async {
    final res = await _dio.get('/books/$bookId');
    return AudiobookDetail.fromJson(res.data['data'] as Map<String, dynamic>);
  }

  Future<List<BookSeriesSummary>> getSeriesList() async {
    final res = await _dio.get('/series');
    return (res.data['data'] as List<dynamic>)
        .map((e) => BookSeriesSummary.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<BookSeriesDetail> getSeriesDetail(String seriesId) async {
    final res = await _dio.get('/series/$seriesId');
    return BookSeriesDetail.fromJson(res.data['data'] as Map<String, dynamic>);
  }

  Future<StreamTicket> getChapterStream(String chapterId) async {
    final res = await _dio.get('/chapters/$chapterId/stream');
    return StreamTicket.fromJson(res.data['data'] as Map<String, dynamic>);
  }

  // Playback progress syncing (auto-resume)
  Future<List<PlaybackProgressItem>> getContinueListening() async {
    final res = await _dio.get('/playback/progress/continue-listening');
    return (res.data['data'] as List<dynamic>)
        .map((e) => PlaybackProgressItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<PlaybackProgressItem>> getListeningHistory() async {
    final res = await _dio.get('/playback/progress/history');
    return (res.data['data'] as List<dynamic>)
        .map((e) => PlaybackProgressItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<PlaybackProgressItem?> getBookProgress(String bookId) async {
    final res = await _dio.get('/playback/progress/books/$bookId');
    final data = res.data['data'];
    if (data == null) return null;
    return PlaybackProgressItem.fromJson(data as Map<String, dynamic>);
  }

  Future<void> syncProgress({
    required String bookId,
    required String chapterId,
    required int positionSeconds,
    required int durationSeconds,
    required bool completed,
  }) async {
    await _dio.put('/playback/progress', data: {
      'bookId': bookId,
      'chapterId': chapterId,
      'positionSeconds': positionSeconds,
      'durationSeconds': durationSeconds,
      'completed': completed,
    });
  }

  // Library & VIP
  Future<List<AudiobookSummary>> getFavorites() async {
    final res = await _dio.get('/users/me/favorites');
    return (res.data['data'] as List<dynamic>)
        .map((e) => AudiobookSummary.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<void> addFavorite(String bookId) async {
    await _dio.post('/users/me/favorites/$bookId');
  }

  Future<void> removeFavorite(String bookId) async {
    await _dio.delete('/users/me/favorites/$bookId');
  }

  Future<List<VipPackageModel>> getVipPackages() async {
    final res = await _dio.get('/subscriptions/packages');
    return (res.data['data'] as List<dynamic>)
        .map((e) => VipPackageModel.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<void> reportIssue({
    required String bookId,
    String? chapterId,
    required String reason,
    String? details,
  }) async {
    await _dio.post('/moderation/reports', data: {
      'bookId': bookId,
      'chapterId': chapterId,
      'reason': reason,
      'details': details,
    });
  }
}
