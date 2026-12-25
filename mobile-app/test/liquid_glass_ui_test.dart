import 'package:audiobook_mobile/core/api_client.dart';
import 'package:audiobook_mobile/core/auth_state.dart';
import 'package:audiobook_mobile/core/glass_widgets.dart';
import 'package:audiobook_mobile/core/models.dart';
import 'package:audiobook_mobile/core/theme.dart';
import 'package:audiobook_mobile/features/auth/auth_screen.dart';
import 'package:audiobook_mobile/features/settings/user_settings_screen.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:provider/provider.dart';

class _StubApiClient extends ApiClient {
  @override
  Future<String?> readToken() async => null;

  @override
  Future<UserProfile> getMe() async => throw Exception('not signed in');

  @override
  Future<UserProfile> updateProfile({required String displayName}) async =>
      UserProfile(
        id: 'vip-1',
        email: 'vip@audiobook.local',
        displayName: displayName,
        role: 'PREMIUM_USER',
        status: 'ACTIVE',
        vipActive: true,
      );
}

void main() {
  testWidgets('LiquidGlassBottomDock renders 4 tabs and switches selection',
      (tester) async {
    int selected = 0;
    await tester.pumpWidget(
      MaterialApp(
        theme: AppTheme.darkTheme,
        home: Scaffold(
          body: LiquidGlassBackground(
            child: StatefulBuilder(
              builder: (context, setState) {
                return Align(
                  alignment: Alignment.bottomCenter,
                  child: LiquidGlassBottomDock(
                    selectedIndex: selected,
                    onSelected: (idx) => setState(() => selected = idx),
                    items: const [
                      GlassDockItem(
                        icon: Icons.home_outlined,
                        activeIcon: Icons.home_rounded,
                        label: 'Home',
                      ),
                      GlassDockItem(
                        icon: Icons.search_rounded,
                        activeIcon: Icons.search_rounded,
                        label: 'Explore',
                      ),
                      GlassDockItem(
                        icon: Icons.library_books_outlined,
                        activeIcon: Icons.library_books_rounded,
                        label: 'Library',
                      ),
                      GlassDockItem(
                        icon: Icons.workspace_premium_outlined,
                        activeIcon: Icons.workspace_premium_rounded,
                        label: 'VIP',
                      ),
                    ],
                  ),
                );
              },
            ),
          ),
        ),
      ),
    );

    expect(find.text('Home'), findsOneWidget);
    expect(find.text('Explore'), findsOneWidget);
    expect(find.text('Library'), findsOneWidget);
    expect(find.text('VIP'), findsOneWidget);

    await tester.tap(find.text('Library'));
    await tester.pumpAndSettle();
    expect(selected, 2);
  });

  testWidgets('AuthScreen renders Liquid Glass toggle and demo accounts',
      (tester) async {
    final api = _StubApiClient();
    final auth = AuthState(api);

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthState>.value(
        value: auth,
        child: MaterialApp(
          theme: AppTheme.darkTheme,
          home: const AuthScreen(),
        ),
      ),
    );

    expect(find.text('Aurelia'), findsOneWidget);
    expect(find.text('Golden Stories, Anytime'), findsOneWidget);
    expect(find.text('Sign In'), findsNWidgets(2)); // toggle pill + submit CTA
    expect(find.text('Register'), findsOneWidget);
    expect(find.text('Free User'), findsOneWidget);
    expect(find.text('VIP User'), findsOneWidget);

    await tester.tap(find.text('Register'));
    await tester.pumpAndSettle();
    expect(find.text('Display Name'), findsOneWidget);
    expect(find.text('Create Account'), findsOneWidget);
  });

  testWidgets('UserSettingsScreen displays VIP blue star mark and updates name',
      (tester) async {
    final api = _StubApiClient();
    final auth = AuthState(api)
      ..setUser(
        const UserProfile(
          id: 'vip-1',
          email: 'vip@audiobook.local',
          displayName: 'Liam VIP',
          role: 'PREMIUM_USER',
          status: 'ACTIVE',
          vipActive: true,
        ),
      );

    await tester.pumpWidget(
      MultiProvider(
        providers: [
          Provider<ApiClient>.value(value: api),
          ChangeNotifierProvider<AuthState>.value(value: auth),
        ],
        child: MaterialApp(
          theme: AppTheme.darkTheme,
          home: const UserSettingsScreen(),
        ),
      ),
    );

    expect(find.text('User Settings'), findsOneWidget);
    expect(find.text('Change Photo'), findsOneWidget);
    expect(find.byType(LiquidVipStarMark), findsWidgets);

    await tester.enterText(
      find.widgetWithText(TextFormField, 'Liam VIP'),
      'Liam Star',
    );
    await tester.ensureVisible(find.text('Save Name'));
    await tester.tap(find.text('Save Name'));
    await tester.pumpAndSettle();

    expect(auth.user?.displayName, 'Liam Star');
    expect(find.text('Display name saved!'), findsOneWidget);
  });

  testWidgets('LiquidReleaseStatusBadge and LiquidEpisodeCountBadge render full labels',
      (tester) async {
    await tester.pumpWidget(
      MaterialApp(
        theme: AppTheme.darkTheme,
        home: const Scaffold(
          body: Column(
            children: [
              LiquidReleaseStatusBadge(releaseStatus: 'ONGOING'),
              LiquidReleaseStatusBadge(releaseStatus: 'COMPLETED'),
              LiquidReleaseStatusBadge(releaseStatus: 'HIATUS'),
              LiquidEpisodeCountBadge(count: 1),
              LiquidEpisodeCountBadge(count: 2, includeReleased: true),
            ],
          ),
        ),
      ),
    );

    expect(find.text('Releasing'), findsOneWidget);
    expect(find.text('Finished'), findsOneWidget);
    expect(find.text('Hiatus'), findsOneWidget);
    expect(find.text('1 Episode'), findsOneWidget);
    expect(find.text('2 Episodes Released'), findsOneWidget);
  });
}
