import 'dart:typed_data';
import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';
import 'package:provider/provider.dart';
import '../../core/api_client.dart';
import '../../core/auth_state.dart';
import '../../core/glass_widgets.dart';
import '../../core/theme.dart';

class UserSettingsScreen extends StatefulWidget {
  const UserSettingsScreen({super.key});

  @override
  State<UserSettingsScreen> createState() => _UserSettingsScreenState();
}

class _UserSettingsScreenState extends State<UserSettingsScreen> {
  final _nameFormKey = GlobalKey<FormState>();
  final _passwordFormKey = GlobalKey<FormState>();

  late final TextEditingController _nameCtrl;
  final TextEditingController _currentPasswordCtrl = TextEditingController();
  final TextEditingController _newPasswordCtrl = TextEditingController();
  final TextEditingController _confirmPasswordCtrl = TextEditingController();
  final ImagePicker _picker = ImagePicker();

  bool _savingName = false;
  bool _savingPassword = false;
  bool _uploadingAvatar = false;
  bool _obscureCurrent = true;
  bool _obscureNew = true;
  bool _obscureConfirm = true;

  @override
  void initState() {
    super.initState();
    final user = context.read<AuthState>().user;
    _nameCtrl = TextEditingController(text: user?.displayName ?? '');
  }

  @override
  void dispose() {
    _nameCtrl.dispose();
    _currentPasswordCtrl.dispose();
    _newPasswordCtrl.dispose();
    _confirmPasswordCtrl.dispose();
    super.dispose();
  }

  void _showSnack(String message, {bool isError = false}) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(message),
        backgroundColor: isError
            ? const Color(0xE6B91C5C)
            : const Color(0xE63D368E),
      ),
    );
  }

  (String, String)? _detectImageMeta(Uint8List bytes, String originalName) {
    if (bytes.length >= 3 &&
        bytes[0] == 0xFF &&
        bytes[1] == 0xD8 &&
        bytes[2] == 0xFF) {
      return ('image/jpeg', 'avatar.jpg');
    }
    if (bytes.length >= 8 &&
        bytes[0] == 0x89 &&
        bytes[1] == 0x50 &&
        bytes[2] == 0x4E &&
        bytes[3] == 0x47 &&
        bytes[4] == 0x0D &&
        bytes[5] == 0x0A &&
        bytes[6] == 0x1A &&
        bytes[7] == 0x0A) {
      return ('image/png', 'avatar.png');
    }
    if (bytes.length >= 12 &&
        bytes[0] == 0x52 && // R
        bytes[1] == 0x49 && // I
        bytes[2] == 0x46 && // F
        bytes[3] == 0x46 && // F
        bytes[8] == 0x57 && // W
        bytes[9] == 0x45 && // E
        bytes[10] == 0x42 && // B
        bytes[11] == 0x50) {
      return ('image/webp', 'avatar.webp');
    }
    final lower = originalName.toLowerCase();
    if (lower.endsWith('.png')) return ('image/png', 'avatar.png');
    if (lower.endsWith('.webp')) return ('image/webp', 'avatar.webp');
    if (lower.endsWith('.jpg') || lower.endsWith('.jpeg')) {
      return ('image/jpeg', 'avatar.jpg');
    }
    return null;
  }

  Future<void> _pickAndUploadAvatar() async {
    if (_uploadingAvatar) return;
    try {
      final picked = await _picker.pickImage(
        source: ImageSource.gallery,
        maxWidth: 1024,
        maxHeight: 1024,
        imageQuality: 88,
      );
      if (picked == null || !mounted) return;

      final bytes = await picked.readAsBytes();
      if (bytes.length > 5 * 1024 * 1024) {
        _showSnack('Profile picture must be 5 MB or smaller.', isError: true);
        return;
      }
      final meta = _detectImageMeta(bytes, picked.name);
      if (meta == null) {
        _showSnack('Please choose a valid JPEG, PNG, or WebP image.',
            isError: true);
        return;
      }

      if (!mounted) return;
      setState(() => _uploadingAvatar = true);
      final api = context.read<ApiClient>();
      final auth = context.read<AuthState>();
      final updated = await api.uploadAvatar(
        bytes: bytes,
        mimeType: meta.$1,
        filename: meta.$2,
      );
      auth.setUser(updated);
      _showSnack('Profile picture updated!');
    } catch (err) {
      if (!mounted) return;
      final api = context.read<ApiClient>();
      _showSnack(api.extractError(err), isError: true);
    } finally {
      if (mounted) setState(() => _uploadingAvatar = false);
    }
  }

  Future<void> _removeAvatar() async {
    if (_uploadingAvatar) return;
    setState(() => _uploadingAvatar = true);
    final api = context.read<ApiClient>();
    final auth = context.read<AuthState>();
    try {
      final updated = await api.removeAvatar();
      auth.setUser(updated);
      _showSnack('Profile picture removed.');
    } catch (err) {
      _showSnack(api.extractError(err), isError: true);
    } finally {
      if (mounted) setState(() => _uploadingAvatar = false);
    }
  }

  Future<void> _saveDisplayName() async {
    if (!(_nameFormKey.currentState?.validate() ?? false) || _savingName) {
      return;
    }
    setState(() => _savingName = true);
    final api = context.read<ApiClient>();
    final auth = context.read<AuthState>();
    try {
      final updated = await api.updateProfile(
        displayName: _nameCtrl.text.trim(),
      );
      auth.setUser(updated);
      _nameCtrl.text = updated.displayName;
      _showSnack('Display name saved!');
    } catch (err) {
      _showSnack(api.extractError(err), isError: true);
    } finally {
      if (mounted) setState(() => _savingName = false);
    }
  }

  Future<void> _updatePassword() async {
    if (!(_passwordFormKey.currentState?.validate() ?? false) ||
        _savingPassword) {
      return;
    }
    setState(() => _savingPassword = true);
    final api = context.read<ApiClient>();
    try {
      await api.changePassword(
        currentPassword: _currentPasswordCtrl.text,
        newPassword: _newPasswordCtrl.text,
      );
      _currentPasswordCtrl.clear();
      _newPasswordCtrl.clear();
      _confirmPasswordCtrl.clear();
      _showSnack('Password updated successfully!');
    } catch (err) {
      _showSnack(api.extractError(err), isError: true);
    } finally {
      if (mounted) setState(() => _savingPassword = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final user = context.watch<AuthState>().user;
    final isVip = user?.vipActive ?? false;

    return Scaffold(
      backgroundColor: AppTheme.bgDeep,
      body: LiquidGlassBackground(
        variant: LiquidBackdropVariant.home,
        child: SafeArea(
          child: Column(
            children: [
              // Top bar
              Padding(
                padding: const EdgeInsets.fromLTRB(18, 10, 18, 8),
                child: Row(
                  children: [
                    LiquidGlassIconButton(
                      icon: Icons.arrow_back_ios_new_rounded,
                      iconSize: 18,
                      tooltip: 'Back',
                      onPressed: () => Navigator.of(context).pop(),
                    ),
                    const SizedBox(width: 12),
                    const Expanded(
                      child: Text(
                        'User Settings',
                        style: TextStyle(
                          fontSize: 20,
                          fontWeight: FontWeight.w800,
                          letterSpacing: -0.3,
                        ),
                      ),
                    ),
                    if (isVip) const LiquidVipStarMark(size: 26),
                  ],
                ),
              ),
              Expanded(
                child: user == null
                    ? const Center(child: Text('Please sign in first.'))
                    : ListView(
                        padding: const EdgeInsets.fromLTRB(20, 10, 20, 32),
                        children: [
                          // Profile Photo & VIP Blue Star Header Card
                          LiquidGlassCard(
                            borderRadius: 26,
                            padding: const EdgeInsets.all(20),
                            borderColor: isVip
                                ? const Color(0x997FD0FF)
                                : AppTheme.glassBorder,
                            child: Column(
                              children: [
                                Stack(
                                  clipBehavior: Clip.none,
                                  children: [
                                    UserAvatarCircle(
                                      user: user,
                                      size: 92,
                                      showVipStar: isVip,
                                      onTap: _pickAndUploadAvatar,
                                    ),
                                    if (_uploadingAvatar)
                                      Positioned.fill(
                                        child: DecoratedBox(
                                          decoration: BoxDecoration(
                                            shape: BoxShape.circle,
                                            color: Colors.black
                                                .withValues(alpha: 0.45),
                                          ),
                                          child: const Center(
                                            child: SizedBox(
                                              width: 26,
                                              height: 26,
                                              child: CircularProgressIndicator(
                                                strokeWidth: 2.6,
                                              ),
                                            ),
                                          ),
                                        ),
                                      ),
                                  ],
                                ),
                                const SizedBox(height: 14),
                                Row(
                                  mainAxisAlignment: MainAxisAlignment.center,
                                  mainAxisSize: MainAxisSize.min,
                                  children: [
                                    Flexible(
                                      child: Text(
                                        user.displayName,
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: const TextStyle(
                                          fontSize: 21,
                                          fontWeight: FontWeight.w800,
                                          letterSpacing: -0.3,
                                        ),
                                      ),
                                    ),
                                    if (isVip) ...[
                                      const SizedBox(width: 7),
                                      const LiquidVipStarMark(size: 22),
                                    ],
                                  ],
                                ),
                                const SizedBox(height: 4),
                                Text(
                                  user.email,
                                  style: const TextStyle(
                                    color: AppTheme.textSecondary,
                                    fontSize: 13,
                                  ),
                                ),
                                const SizedBox(height: 8),
                                Container(
                                  padding: const EdgeInsets.symmetric(
                                    horizontal: 12,
                                    vertical: 5,
                                  ),
                                  decoration: BoxDecoration(
                                    borderRadius: BorderRadius.circular(999),
                                    color: isVip
                                        ? const Color(0x38289BFF)
                                        : Colors.white.withValues(alpha: 0.14),
                                    border: Border.all(
                                      color: isVip
                                          ? const Color(0x997FD0FF)
                                          : AppTheme.glassBorder,
                                    ),
                                  ),
                                  child: Row(
                                    mainAxisSize: MainAxisSize.min,
                                    children: [
                                      if (isVip) ...[
                                        const LiquidVipStarMark(size: 15),
                                        const SizedBox(width: 6),
                                      ],
                                      Text(
                                        isVip
                                            ? (user.vipExpiresAt != null
                                                ? 'VIP · Until ${user.vipExpiresAt!.toLocal().toString().split(' ').first}'
                                                : 'VIP Member')
                                            : 'Free Listener',
                                        style: TextStyle(
                                          fontSize: 12,
                                          fontWeight: FontWeight.w700,
                                          color: isVip
                                              ? const Color(0xFFDDF1FF)
                                              : AppTheme.textSecondary,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                                const SizedBox(height: 16),
                                Wrap(
                                  spacing: 10,
                                  runSpacing: 8,
                                  alignment: WrapAlignment.center,
                                  children: [
                                    LiquidGlassPill(
                                      label: _uploadingAvatar
                                          ? 'Uploading...'
                                          : 'Change Photo',
                                      icon: Icons.photo_camera_rounded,
                                      selected: true,
                                      onTap: _pickAndUploadAvatar,
                                    ),
                                    if (user.avatarUrl != null &&
                                        user.avatarUrl!.isNotEmpty)
                                      LiquidGlassPill(
                                        label: 'Remove',
                                        icon: Icons.delete_outline_rounded,
                                        selected: false,
                                        onTap: _removeAvatar,
                                      ),
                                  ],
                                ),
                                const SizedBox(height: 6),
                                const Text(
                                  'JPEG, PNG, or WebP · Max 5 MB',
                                  style: TextStyle(
                                    color: AppTheme.textMuted,
                                    fontSize: 11,
                                  ),
                                ),
                              ],
                            ),
                          ),
                          const SizedBox(height: 18),
                          // Display Name Form
                          LiquidGlassCard(
                            borderRadius: 24,
                            padding: const EdgeInsets.all(18),
                            child: Form(
                              key: _nameFormKey,
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.stretch,
                                children: [
                                  const Row(
                                    children: [
                                      Icon(
                                        Icons.badge_rounded,
                                        size: 20,
                                        color: Colors.white,
                                      ),
                                      SizedBox(width: 8),
                                      Text(
                                        'Display Name',
                                        style: TextStyle(
                                          fontSize: 16.5,
                                          fontWeight: FontWeight.w700,
                                        ),
                                      ),
                                    ],
                                  ),
                                  const SizedBox(height: 4),
                                  Text(
                                    isVip
                                        ? 'Your VIP blue star badge appears automatically beside your name.'
                                        : 'Shown in your greeting and profile menu.',
                                    style: const TextStyle(
                                      color: AppTheme.textSecondary,
                                      fontSize: 12.5,
                                    ),
                                  ),
                                  const SizedBox(height: 14),
                                  TextFormField(
                                    controller: _nameCtrl,
                                    decoration: InputDecoration(
                                      labelText: 'Name',
                                      prefixIcon:
                                          const Icon(Icons.person_outline),
                                      suffixIcon: isVip
                                          ? const Padding(
                                              padding:
                                                  EdgeInsets.only(right: 12),
                                              child: LiquidVipStarMark(
                                                size: 20,
                                              ),
                                            )
                                          : null,
                                      suffixIconConstraints: isVip
                                          ? const BoxConstraints(
                                              minWidth: 32,
                                              minHeight: 32,
                                            )
                                          : null,
                                    ),
                                    validator: (v) {
                                      final trimmed = v?.trim() ?? '';
                                      if (trimmed.length < 2) {
                                        return 'Name must be at least 2 characters';
                                      }
                                      if (trimmed.length > 120) {
                                        return 'Name must be 120 characters or fewer';
                                      }
                                      return null;
                                    },
                                  ),
                                  const SizedBox(height: 14),
                                  _GradientActionButton(
                                    label: _savingName
                                        ? 'Saving...'
                                        : 'Save Name',
                                    icon: Icons.check_rounded,
                                    onPressed:
                                        _savingName ? null : _saveDisplayName,
                                  ),
                                ],
                              ),
                            ),
                          ),
                          const SizedBox(height: 18),
                          // Change Password Form
                          LiquidGlassCard(
                            borderRadius: 24,
                            padding: const EdgeInsets.all(18),
                            child: Form(
                              key: _passwordFormKey,
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.stretch,
                                children: [
                                  const Row(
                                    children: [
                                      Icon(
                                        Icons.lock_reset_rounded,
                                        size: 20,
                                        color: Colors.white,
                                      ),
                                      SizedBox(width: 8),
                                      Text(
                                        'Change Password',
                                        style: TextStyle(
                                          fontSize: 16.5,
                                          fontWeight: FontWeight.w700,
                                        ),
                                      ),
                                    ],
                                  ),
                                  const SizedBox(height: 4),
                                  const Text(
                                    'Use at least 8 characters for your new password.',
                                    style: TextStyle(
                                      color: AppTheme.textSecondary,
                                      fontSize: 12.5,
                                    ),
                                  ),
                                  const SizedBox(height: 14),
                                  TextFormField(
                                    controller: _currentPasswordCtrl,
                                    obscureText: _obscureCurrent,
                                    decoration: InputDecoration(
                                      labelText: 'Current Password',
                                      prefixIcon:
                                          const Icon(Icons.lock_outline),
                                      suffixIcon: IconButton(
                                        icon: Icon(
                                          _obscureCurrent
                                              ? Icons.visibility_outlined
                                              : Icons.visibility_off_outlined,
                                        ),
                                        onPressed: () => setState(() =>
                                            _obscureCurrent = !_obscureCurrent),
                                      ),
                                    ),
                                    validator: (v) =>
                                        (v == null || v.isEmpty)
                                            ? 'Enter your current password'
                                            : null,
                                  ),
                                  const SizedBox(height: 12),
                                  TextFormField(
                                    controller: _newPasswordCtrl,
                                    obscureText: _obscureNew,
                                    decoration: InputDecoration(
                                      labelText: 'New Password',
                                      prefixIcon:
                                          const Icon(Icons.key_outlined),
                                      suffixIcon: IconButton(
                                        icon: Icon(
                                          _obscureNew
                                              ? Icons.visibility_outlined
                                              : Icons.visibility_off_outlined,
                                        ),
                                        onPressed: () => setState(
                                            () => _obscureNew = !_obscureNew),
                                      ),
                                    ),
                                    validator: (v) {
                                      if (v == null || v.length < 8) {
                                        return 'Minimum 8 characters';
                                      }
                                      if (v == _currentPasswordCtrl.text) {
                                        return 'Choose a different password';
                                      }
                                      return null;
                                    },
                                  ),
                                  const SizedBox(height: 12),
                                  TextFormField(
                                    controller: _confirmPasswordCtrl,
                                    obscureText: _obscureConfirm,
                                    decoration: InputDecoration(
                                      labelText: 'Confirm New Password',
                                      prefixIcon: const Icon(
                                          Icons.verified_user_outlined),
                                      suffixIcon: IconButton(
                                        icon: Icon(
                                          _obscureConfirm
                                              ? Icons.visibility_outlined
                                              : Icons.visibility_off_outlined,
                                        ),
                                        onPressed: () => setState(() =>
                                            _obscureConfirm = !_obscureConfirm),
                                      ),
                                    ),
                                    validator: (v) =>
                                        v != _newPasswordCtrl.text
                                            ? 'Passwords do not match'
                                            : null,
                                  ),
                                  const SizedBox(height: 14),
                                  _GradientActionButton(
                                    label: _savingPassword
                                        ? 'Updating...'
                                        : 'Update Password',
                                    icon: Icons.shield_rounded,
                                    gradient: AppTheme.pinkGlowGradient,
                                    onPressed: _savingPassword
                                        ? null
                                        : _updatePassword,
                                  ),
                                ],
                              ),
                            ),
                          ),
                          const SizedBox(height: 18),
                          // Sign Out Card
                          LiquidGlassCard(
                            borderRadius: 20,
                            padding: const EdgeInsets.symmetric(
                              horizontal: 16,
                              vertical: 14,
                            ),
                            onTap: () {
                              Navigator.of(context).pop();
                              context.read<AuthState>().logout();
                            },
                            child: const Row(
                              children: [
                                Icon(
                                  Icons.logout_rounded,
                                  color: Color(0xFFFFA3C6),
                                ),
                                SizedBox(width: 12),
                                Expanded(
                                  child: Text(
                                    'Sign out',
                                    style: TextStyle(
                                      fontWeight: FontWeight.w700,
                                      fontSize: 15,
                                    ),
                                  ),
                                ),
                                Icon(
                                  Icons.chevron_right_rounded,
                                  color: AppTheme.textSecondary,
                                ),
                              ],
                            ),
                          ),
                        ],
                      ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _GradientActionButton extends StatelessWidget {
  final String label;
  final IconData icon;
  final VoidCallback? onPressed;
  final Gradient gradient;

  const _GradientActionButton({
    required this.label,
    required this.icon,
    required this.onPressed,
    this.gradient = AppTheme.primaryGradient,
  });

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: BoxDecoration(
        gradient: gradient,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: Colors.white.withValues(alpha: 0.50)),
        boxShadow: [
          BoxShadow(
            color: AppTheme.primary.withValues(alpha: 0.36),
            blurRadius: 14,
            offset: const Offset(0, 6),
          ),
        ],
      ),
      child: ElevatedButton.icon(
        style: ElevatedButton.styleFrom(
          backgroundColor: Colors.transparent,
          shadowColor: Colors.transparent,
          padding: const EdgeInsets.symmetric(vertical: 14),
        ),
        icon: Icon(icon, size: 19),
        label: Text(label),
        onPressed: onPressed,
      ),
    );
  }
}
