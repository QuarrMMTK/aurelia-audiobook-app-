import 'package:audiobook_mobile/core/api_client.dart';
import 'package:audiobook_mobile/core/auth_state.dart';
import 'package:audiobook_mobile/core/models.dart';
import 'package:flutter_test/flutter_test.dart';

class _FakeApiClient extends ApiClient {
  String? storedToken;
  UserProfile? meProfile;
  bool throwOnGetMe = false;

  @override
  Future<String?> readToken() async => storedToken;

  @override
  Future<void> saveToken(String token) async {
    storedToken = token;
  }

  @override
  Future<void> clearToken() async {
    storedToken = null;
  }

  @override
  Future<UserProfile> getMe() async {
    if (throwOnGetMe || meProfile == null) {
      throw Exception('Unauthorized');
    }
    return meProfile!;
  }

  @override
  Future<(String, UserProfile)> login(String email, String password) async {
    final user = UserProfile(
      id: 'u-1',
      email: email,
      displayName: 'Demo Listener',
      role: 'USER',
      status: 'ACTIVE',
      vipActive: false,
    );
    storedToken = 'jwt-token';
    return ('jwt-token', user);
  }
}

void main() {
  test('restoreSession clears token when getMe fails', () async {
    final api = _FakeApiClient()
      ..storedToken = 'stale'
      ..throwOnGetMe = true;
    final state = AuthState(api);

    await state.restoreSession();

    expect(state.isInitialized, isTrue);
    expect(state.isAuthenticated, isFalse);
    expect(api.storedToken, isNull);
  });

  test('login updates user and logout clears session', () async {
    final api = _FakeApiClient();
    final state = AuthState(api);

    await state.login('user@audiobook.local', 'User123!');
    expect(state.isAuthenticated, isTrue);
    expect(state.user?.email, 'user@audiobook.local');

    await state.logout();
    expect(state.isAuthenticated, isFalse);
    expect(api.storedToken, isNull);
  });
}
