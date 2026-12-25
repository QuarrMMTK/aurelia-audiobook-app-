import 'package:audiobook_mobile/core/constants.dart';
import 'package:audiobook_mobile/core/models.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('formatDuration', () {
    test('formats minutes and seconds under one hour', () {
      expect(formatDuration(Duration.zero), '00:00');
      expect(formatDuration(const Duration(seconds: 65)), '01:05');
      expect(formatDuration(const Duration(minutes: 59, seconds: 59)), '59:59');
    });

    test('includes hours when duration is one hour or more', () {
      expect(formatDuration(const Duration(hours: 1, minutes: 2, seconds: 9)), '1:02:09');
    });

    test('clamps negative durations to zero', () {
      expect(formatDuration(const Duration(seconds: -10)), '00:00');
    });

    test('resolves relative local cover URLs against API origin', () {
      expect(AppConstants.resolveMediaUrl(null), isNull);
      expect(
        AppConstants.resolveMediaUrl('https://cdn.example.com/a.jpg'),
        'https://cdn.example.com/a.jpg',
      );
      expect(
        AppConstants.resolveMediaUrl('/api/v1/covers/book-1.png'),
        'http://10.0.2.2:8080/api/v1/covers/book-1.png',
      );
    });
  });

  group('Model JSON parsing', () {
    test('parses AudiobookDetail with locked VIP chapter', () {
      final detail = AudiobookDetail.fromJson({
        'id': 'b-1',
        'title': 'Orbital Architecture',
        'author': 'Dr. Kenji Sato',
        'category': 'Science',
        'vipOnly': true,
        'totalDurationSec': 3100,
        'favorited': true,
        'chapters': [
          {
            'id': 'c-1',
            'bookId': 'b-1',
            'chapterNumber': 1,
            'title': 'Pressurized Quiet',
            'durationSeconds': 1500,
            'vipOnly': true,
            'locked': true,
          }
        ],
      });

      expect(detail.title, 'Orbital Architecture');
      expect(detail.favorited, isTrue);
      expect(detail.chapters.length, 1);
      expect(detail.chapters.first.locked, isTrue);
      expect(detail.chapters.first.vipOnly, isTrue);
    });

    test('clamps PlaybackProgressItem ratio safely', () {
      final item = PlaybackProgressItem.fromJson({
        'bookId': 'b-1',
        'bookTitle': 'Midnight Harbor',
        'bookAuthor': 'Elena Vance',
        'chapterId': 'c-1',
        'chapterNumber': 1,
        'chapterTitle': 'Fog Signal',
        'positionSeconds': 500,
        'durationSeconds': 0,
        'completed': false,
        'lastPlayedAt': '2026-12-25T10:00:00Z',
      });
      expect(item.ratio, 0.0);

      final half = PlaybackProgressItem.fromJson({
        'bookId': 'b-1',
        'bookTitle': 'Midnight Harbor',
        'bookAuthor': 'Elena Vance',
        'chapterId': 'c-1',
        'chapterNumber': 1,
        'chapterTitle': 'Fog Signal',
        'positionSeconds': 50,
        'durationSeconds': 100,
        'completed': false,
        'lastPlayedAt': '2026-12-25T10:00:00Z',
      });
      expect(half.ratio, 0.5);
    });

    test('parses BookSeriesDetail with ordered books', () {
      final series = BookSeriesDetail.fromJson({
        'id': 's-1',
        'title': 'Coastal Noir Collection',
        'books': [
          {
            'id': 'b-1',
            'title': 'Midnight Harbor',
            'author': 'Elena Vance',
            'category': 'Mystery',
            'vipOnly': false,
            'totalDurationSec': 2400,
            'chapterCount': 2,
            'seriesId': 's-1',
            'seriesTitle': 'Coastal Noir Collection',
            'seriesOrder': 1,
          }
        ],
      });

      expect(series.title, 'Coastal Noir Collection');
      expect(series.books.length, 1);
      expect(series.books.first.seriesOrder, 1);
    });

    test('parses releaseStatus and formats releasedEpisodesLabel', () {
      final single = AudiobookSummary.fromJson({
        'id': 'b-2',
        'title': 'Single Ep',
        'author': 'A',
        'category': 'Mystery',
        'vipOnly': false,
        'releaseStatus': 'HIATUS',
        'totalDurationSec': 600,
        'chapterCount': 1,
      });
      expect(single.releaseStatus, 'HIATUS');
      expect(single.episodesLabel, '1 Episode');
      expect(single.releasedEpisodesLabel, '1 Episode Released');

      final many = AudiobookSummary.fromJson({
        'id': 'b-3',
        'title': 'Many Eps',
        'author': 'B',
        'category': 'Science',
        'vipOnly': true,
        'releaseStatus': 'COMPLETED',
        'totalDurationSec': 3600,
        'chapterCount': 12,
      });
      expect(many.releaseStatus, 'COMPLETED');
      expect(many.episodesLabel, '12 Episodes');
      expect(many.releasedEpisodesLabel, '12 Episodes Released');
    });
  });
}
