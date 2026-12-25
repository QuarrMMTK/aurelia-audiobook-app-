import 'package:flutter/foundation.dart';
import 'api_client.dart';
import 'models.dart';

class AuthState extends ChangeNotifier {
  final ApiClient api;

  UserProfile? _user;
  bool _initialized = false;
  bool _loading = false;

  AuthState(this.api);

  UserProfile? get user => _user;
  bool get isAuthenticated => _user != null;
  bool get isInitialized => _initialized;
  bool get isLoading => _loading;

  Future<void> restoreSession() async {
    final token = await api.readToken();
    if (token == null || token.isEmpty) {
      _initialized = true;
      notifyListeners();
      return;
    }
    try {
      _user = await api.getMe();
    } catch (_) {
      await api.clearToken();
      _user = null;
    } finally {
      _initialized = true;
      notifyListeners();
    }
  }

  Future<void> login(String email, String password) async {
    _loading = true;
    notifyListeners();
    try {
      final (_, profile) = await api.login(email, password);
      _user = profile;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<void> register(String email, String password, String displayName) async {
    _loading = true;
    notifyListeners();
    try {
      final (_, profile) = await api.register(email, password, displayName);
      _user = profile;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  void setUser(UserProfile user) {
    _user = user;
    notifyListeners();
  }

  Future<void> refreshUser() async {
    if (!isAuthenticated) return;
    _user = await api.getMe();
    notifyListeners();
  }

  Future<void> logout() async {
    await api.clearToken();
    _user = null;
    notifyListeners();
  }
}
