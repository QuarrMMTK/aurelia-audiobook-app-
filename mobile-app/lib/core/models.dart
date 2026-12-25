class UserProfile {
  final String id;
  final String email;
  final String displayName;
  final String role;
  final String status;
  final bool vipActive;
  final DateTime? vipExpiresAt;
  final String? avatarUrl;

  const UserProfile({
    required this.id,
    required this.email,
    required this.displayName,
    required this.role,
    required this.status,
    required this.vipActive,
    this.vipExpiresAt,
    this.avatarUrl,
  });

  factory UserProfile.fromJson(Map<String, dynamic> json) => UserProfile(
        id: json['id'] as String,
        email: json['email'] as String,
        displayName: json['displayName'] as String,
        role: json['role'] as String,
        status: json['status'] as String,
        vipActive: json['vipActive'] as bool? ?? false,
        vipExpiresAt: json['vipExpiresAt'] != null
            ? DateTime.tryParse(json['vipExpiresAt'] as String)
            : null,
        avatarUrl: json['avatarUrl'] as String?,
      );
}

class ChapterModel {
  final String id;
  final String bookId;
  final int chapterNumber;
  final String title;
  final int durationSeconds;
  final bool vipOnly;
  final bool locked;

  const ChapterModel({
    required this.id,
    required this.bookId,
    required this.chapterNumber,
    required this.title,
    required this.durationSeconds,
    required this.vipOnly,
    required this.locked,
  });

  factory ChapterModel.fromJson(Map<String, dynamic> json) => ChapterModel(
        id: json['id'] as String,
        bookId: json['bookId'] as String,
        chapterNumber: json['chapterNumber'] as int? ?? 1,
        title: json['title'] as String,
        durationSeconds: json['durationSeconds'] as int? ?? 0,
        vipOnly: json['vipOnly'] as bool? ?? false,
        locked: json['locked'] as bool? ?? false,
      );
}

class BookSeriesSummary {
  final String id;
  final String title;
  final String? description;
  final String? coverUrl;
  final int bookCount;
  final int publishedBookCount;

  const BookSeriesSummary({
    required this.id,
    required this.title,
    this.description,
    this.coverUrl,
    required this.bookCount,
    required this.publishedBookCount,
  });

  factory BookSeriesSummary.fromJson(Map<String, dynamic> json) =>
      BookSeriesSummary(
        id: json['id'] as String,
        title: json['title'] as String,
        description: json['description'] as String?,
        coverUrl: json['coverUrl'] as String?,
        bookCount: json['bookCount'] as int? ?? 0,
        publishedBookCount: json['publishedBookCount'] as int? ?? 0,
      );
}

class BookSeriesDetail {
  final String id;
  final String title;
  final String? description;
  final String? coverUrl;
  final List<AudiobookSummary> books;

  const BookSeriesDetail({
    required this.id,
    required this.title,
    this.description,
    this.coverUrl,
    required this.books,
  });

  factory BookSeriesDetail.fromJson(Map<String, dynamic> json) =>
      BookSeriesDetail(
        id: json['id'] as String,
        title: json['title'] as String,
        description: json['description'] as String?,
        coverUrl: json['coverUrl'] as String?,
        books: (json['books'] as List<dynamic>? ?? [])
            .map((e) => AudiobookSummary.fromJson(e as Map<String, dynamic>))
            .toList(),
      );
}

class AudiobookSummary {
  final String id;
  final String title;
  final String author;
  final String? narrator;
  final String category;
  final String? coverUrl;
  final bool vipOnly;
  final String releaseStatus;
  final int totalDurationSec;
  final int chapterCount;
  final String? seriesId;
  final String? seriesTitle;
  final int? seriesOrder;

  const AudiobookSummary({
    required this.id,
    required this.title,
    required this.author,
    this.narrator,
    required this.category,
    this.coverUrl,
    required this.vipOnly,
    this.releaseStatus = 'ONGOING',
    required this.totalDurationSec,
    required this.chapterCount,
    this.seriesId,
    this.seriesTitle,
    this.seriesOrder,
  });

  String get episodesLabel =>
      '$chapterCount Episode${chapterCount == 1 ? '' : 's'}';

  String get releasedEpisodesLabel =>
      '$chapterCount Episode${chapterCount == 1 ? '' : 's'} Released';

  factory AudiobookSummary.fromJson(Map<String, dynamic> json) => AudiobookSummary(
        id: json['id'] as String,
        title: json['title'] as String,
        author: json['author'] as String,
        narrator: json['narrator'] as String?,
        category: json['category'] as String? ?? 'General',
        coverUrl: json['coverUrl'] as String?,
        vipOnly: json['vipOnly'] as bool? ?? false,
        releaseStatus: (json['releaseStatus'] as String?) ?? 'ONGOING',
        totalDurationSec: json['totalDurationSec'] as int? ?? 0,
        chapterCount: json['chapterCount'] as int? ?? 0,
        seriesId: json['seriesId'] as String?,
        seriesTitle: json['seriesTitle'] as String?,
        seriesOrder: json['seriesOrder'] as int?,
      );
}

class AudiobookDetail {
  final String id;
  final String title;
  final String author;
  final String? narrator;
  final String? description;
  final String category;
  final String? coverUrl;
  final bool vipOnly;
  final String releaseStatus;
  final int totalDurationSec;
  final String? seriesId;
  final String? seriesTitle;
  final int? seriesOrder;
  final bool favorited;
  final List<ChapterModel> chapters;

  const AudiobookDetail({
    required this.id,
    required this.title,
    required this.author,
    this.narrator,
    this.description,
    required this.category,
    this.coverUrl,
    required this.vipOnly,
    this.releaseStatus = 'ONGOING',
    required this.totalDurationSec,
    this.seriesId,
    this.seriesTitle,
    this.seriesOrder,
    required this.favorited,
    required this.chapters,
  });

  String get releasedEpisodesLabel =>
      '${chapters.length} Episode${chapters.length == 1 ? '' : 's'} Released';

  factory AudiobookDetail.fromJson(Map<String, dynamic> json) => AudiobookDetail(
        id: json['id'] as String,
        title: json['title'] as String,
        author: json['author'] as String,
        narrator: json['narrator'] as String?,
        description: json['description'] as String?,
        category: json['category'] as String? ?? 'General',
        coverUrl: json['coverUrl'] as String?,
        vipOnly: json['vipOnly'] as bool? ?? false,
        releaseStatus: (json['releaseStatus'] as String?) ?? 'ONGOING',
        totalDurationSec: json['totalDurationSec'] as int? ?? 0,
        seriesId: json['seriesId'] as String?,
        seriesTitle: json['seriesTitle'] as String?,
        seriesOrder: json['seriesOrder'] as int?,
        favorited: json['favorited'] as bool? ?? false,
        chapters: (json['chapters'] as List<dynamic>? ?? [])
            .map((e) => ChapterModel.fromJson(e as Map<String, dynamic>))
            .toList(),
      );
}

class PlaybackProgressItem {
  final String bookId;
  final String bookTitle;
  final String bookAuthor;
  final String? coverUrl;
  final String chapterId;
  final int chapterNumber;
  final String chapterTitle;
  final int positionSeconds;
  final int durationSeconds;
  final bool completed;
  final DateTime lastPlayedAt;

  const PlaybackProgressItem({
    required this.bookId,
    required this.bookTitle,
    required this.bookAuthor,
    this.coverUrl,
    required this.chapterId,
    required this.chapterNumber,
    required this.chapterTitle,
    required this.positionSeconds,
    required this.durationSeconds,
    required this.completed,
    required this.lastPlayedAt,
  });

  double get ratio =>
      durationSeconds <= 0 ? 0.0 : (positionSeconds / durationSeconds).clamp(0.0, 1.0);

  factory PlaybackProgressItem.fromJson(Map<String, dynamic> json) =>
      PlaybackProgressItem(
        bookId: json['bookId'] as String,
        bookTitle: json['bookTitle'] as String,
        bookAuthor: json['bookAuthor'] as String,
        coverUrl: json['coverUrl'] as String?,
        chapterId: json['chapterId'] as String,
        chapterNumber: json['chapterNumber'] as int? ?? 1,
        chapterTitle: json['chapterTitle'] as String,
        positionSeconds: json['positionSeconds'] as int? ?? 0,
        durationSeconds: json['durationSeconds'] as int? ?? 0,
        completed: json['completed'] as bool? ?? false,
        lastPlayedAt: DateTime.tryParse(json['lastPlayedAt'] as String? ?? '') ??
            DateTime.now(),
      );
}

class StreamTicket {
  final String chapterId;
  final String bookId;
  final String title;
  final int durationSeconds;
  final String streamUrl;
  final String mode;

  const StreamTicket({
    required this.chapterId,
    required this.bookId,
    required this.title,
    required this.durationSeconds,
    required this.streamUrl,
    required this.mode,
  });

  factory StreamTicket.fromJson(Map<String, dynamic> json) => StreamTicket(
        chapterId: json['chapterId'] as String,
        bookId: json['bookId'] as String,
        title: json['title'] as String,
        durationSeconds: json['durationSeconds'] as int? ?? 0,
        streamUrl: json['streamUrl'] as String,
        mode: json['mode'] as String? ?? 'DEV_MOCK',
      );
}

class VipPackageModel {
  final String id;
  final String code;
  final String name;
  final String? description;
  final int durationDays;
  final int priceCents;
  final String currency;

  const VipPackageModel({
    required this.id,
    required this.code,
    required this.name,
    this.description,
    required this.durationDays,
    required this.priceCents,
    required this.currency,
  });

  factory VipPackageModel.fromJson(Map<String, dynamic> json) => VipPackageModel(
        id: json['id'] as String,
        code: json['code'] as String,
        name: json['name'] as String,
        description: json['description'] as String?,
        durationDays: json['durationDays'] as int? ?? 30,
        priceCents: json['priceCents'] as int? ?? 0,
        currency: json['currency'] as String? ?? 'USD',
      );
}
