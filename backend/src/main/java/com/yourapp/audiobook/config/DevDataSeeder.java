package com.yourapp.audiobook.config;

import com.yourapp.audiobook.audit.AuditService;
import com.yourapp.audiobook.book.Audiobook;
import com.yourapp.audiobook.book.AudiobookRepository;
import com.yourapp.audiobook.book.BookSeries;
import com.yourapp.audiobook.book.BookSeriesRepository;
import com.yourapp.audiobook.book.BookStatus;
import com.yourapp.audiobook.book.Chapter;
import com.yourapp.audiobook.book.ChapterRepository;
import com.yourapp.audiobook.book.ReleaseStatus;
import com.yourapp.audiobook.moderation.ContentReport;
import com.yourapp.audiobook.moderation.ContentReportRepository;
import com.yourapp.audiobook.playback.PlaybackProgress;
import com.yourapp.audiobook.playback.PlaybackProgressRepository;
import com.yourapp.audiobook.subscription.VipGrant;
import com.yourapp.audiobook.subscription.VipGrantRepository;
import com.yourapp.audiobook.subscription.VipPackage;
import com.yourapp.audiobook.subscription.VipPackageRepository;
import com.yourapp.audiobook.user.User;
import com.yourapp.audiobook.user.UserFavorite;
import com.yourapp.audiobook.user.UserFavoriteRepository;
import com.yourapp.audiobook.user.UserRepository;
import com.yourapp.audiobook.user.UserRole;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final UserRepository userRepository;
    private final VipPackageRepository packageRepository;
    private final VipGrantRepository grantRepository;
    private final AudiobookRepository audiobookRepository;
    private final BookSeriesRepository seriesRepository;
    private final ChapterRepository chapterRepository;
    private final PlaybackProgressRepository progressRepository;
    private final UserFavoriteRepository favoriteRepository;
    private final ContentReportRepository reportRepository;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    public DevDataSeeder(
            UserRepository userRepository,
            VipPackageRepository packageRepository,
            VipGrantRepository grantRepository,
            AudiobookRepository audiobookRepository,
            BookSeriesRepository seriesRepository,
            ChapterRepository chapterRepository,
            PlaybackProgressRepository progressRepository,
            UserFavoriteRepository favoriteRepository,
            ContentReportRepository reportRepository,
            AuditService auditService,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.packageRepository = packageRepository;
        this.grantRepository = grantRepository;
        this.audiobookRepository = audiobookRepository;
        this.seriesRepository = seriesRepository;
        this.chapterRepository = chapterRepository;
        this.progressRepository = progressRepository;
        this.favoriteRepository = favoriteRepository;
        this.reportRepository = reportRepository;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        Instant now = Instant.now();

        User admin = userRepository.save(new User(
                "admin@audiobook.local", passwordEncoder.encode("Admin123!"), "Platform Owner", UserRole.SUPER_ADMIN));
        User mod = userRepository.save(new User(
                "mod@audiobook.local", passwordEncoder.encode("Mod123!"), "Maya Moderator", UserRole.MODERATOR));
        User uploader = userRepository.save(new User(
                "studio@audiobook.local", passwordEncoder.encode("Studio123!"), "Northwind Audio Studio", UserRole.UPLOADER));
        User vipUser = new User(
                "vip@audiobook.local", passwordEncoder.encode("Vip123!"), "Liam VIP Listener", UserRole.PREMIUM_USER);
        vipUser.setVipExpiresAt(now.plus(30, ChronoUnit.DAYS));
        vipUser = userRepository.save(vipUser);
        User listener = userRepository.save(new User(
                "user@audiobook.local", passwordEncoder.encode("User123!"), "Ava Listener", UserRole.USER));

        VipPackage monthly = packageRepository.save(new VipPackage(
                "MONTHLY", "VIP Monthly", "Unlimited VIP audiobooks for 30 days", 30, 999, "USD"));
        VipPackage quarterly = packageRepository.save(new VipPackage(
                "QUARTERLY", "VIP Quarterly", "Best value 90-day listening pass", 90, 2499, "USD"));
        packageRepository.save(new VipPackage(
                "ANNUAL", "VIP Annual", "Full year of early releases and exclusives", 365, 8999, "USD"));

        grantRepository.save(new VipGrant(
                vipUser.getId(), monthly.getId(), admin.getId(),
                now.minus(5, ChronoUnit.DAYS), now.plus(30, ChronoUnit.DAYS),
                monthly.getPriceCents(), "USD", "ADMIN_GRANT", "Demo VIP grant"
        ));
        VipGrant expiredGrant = new VipGrant(
                listener.getId(), quarterly.getId(), admin.getId(),
                now.minus(120, ChronoUnit.DAYS), now.minus(30, ChronoUnit.DAYS),
                quarterly.getPriceCents(), "USD", "PURCHASE", "Expired historical pass"
        );
        expiredGrant.setStatus("EXPIRED");
        grantRepository.save(expiredGrant);

        BookSeries coastalSeries = seriesRepository.save(new BookSeries(
                "Coastal Noir Collection",
                "Atmospheric mysteries set along quiet northern harbors.",
                "https://placehold.co/480x720/1e293b/f8fafc?text=Coastal+Noir",
                uploader.getId()
        ));

        Audiobook book1 = new Audiobook(
                "Midnight Harbor", "Elena Vance", "Marcus Reed",
                "A quiet coastal mystery woven across five fog-drenched nights.",
                "Mystery", "en", false, uploader.getId()
        );
        book1.setStatus(BookStatus.PUBLISHED);
        book1.setReleaseStatus(ReleaseStatus.ONGOING);
        book1.setReviewerId(mod.getId());
        book1.setPublishedAt(now.minus(10, ChronoUnit.DAYS));
        book1.setCoverUrl("https://placehold.co/480x720/1e293b/f8fafc?text=Midnight+Harbor");
        book1.setTotalDurationSec(2400);
        book1.setSeriesId(coastalSeries.getId());
        book1.setSeriesOrder(1);
        book1 = audiobookRepository.save(book1);

        Chapter b1c1 = chapterRepository.save(new Chapter(
                book1.getId(), 1, "Chapter 1: Fog Signal",
                "books/" + book1.getId() + "/chapters/ch1.mp3", "audio/mpeg", 1120, 8_960_000L, false));
        chapterRepository.save(new Chapter(
                book1.getId(), 2, "Chapter 2: The Lantern Keeper",
                "books/" + book1.getId() + "/chapters/ch2.mp3", "audio/mpeg", 1280, 10_240_000L, true));

        Audiobook book2 = new Audiobook(
                "Orbital Architecture", "Dr. Kenji Sato", "Nora Hayes",
                "Designing habitats beyond low Earth orbit—materials, psychology, and acoustics.",
                "Science", "en", true, uploader.getId()
        );
        book2.setStatus(BookStatus.PUBLISHED);
        book2.setReleaseStatus(ReleaseStatus.HIATUS);
        book2.setReviewerId(mod.getId());
        book2.setPublishedAt(now.minus(3, ChronoUnit.DAYS));
        book2.setCoverUrl("https://placehold.co/480x720/0f172a/38bdf8?text=Orbital+Architecture");
        book2.setTotalDurationSec(3100);
        book2 = audiobookRepository.save(book2);

        chapterRepository.save(new Chapter(
                book2.getId(), 1, "Chapter 1: Pressurized Quiet",
                "books/" + book2.getId() + "/chapters/ch1.mp3", "audio/mpeg", 1500, 12_000_000L, true));
        chapterRepository.save(new Chapter(
                book2.getId(), 2, "Chapter 2: Artificial Horizons",
                "books/" + book2.getId() + "/chapters/ch2.mp3", "audio/mpeg", 1600, 12_800_000L, true));

        Audiobook book3 = new Audiobook(
                "Small Systems, Calm Teams", "David Okafor", "Hannah Cole",
                "Field notes on building resilient software services without burnout.",
                "Technology", "en", false, uploader.getId()
        );
        book3.setStatus(BookStatus.PUBLISHED);
        book3.setReleaseStatus(ReleaseStatus.COMPLETED);
        book3.setReviewerId(mod.getId());
        book3.setPublishedAt(now.minus(1, ChronoUnit.DAYS));
        book3.setCoverUrl("https://placehold.co/480x720/14532d/dcfce7?text=Calm+Teams");
        book3.setTotalDurationSec(1860);
        book3 = audiobookRepository.save(book3);

        chapterRepository.save(new Chapter(
                book3.getId(), 1, "Chapter 1: Latency Budgets",
                "books/" + book3.getId() + "/chapters/ch1.mp3", "audio/mpeg", 900, 7_200_000L, false));
        chapterRepository.save(new Chapter(
                book3.getId(), 2, "Chapter 2: Clear Ownership",
                "books/" + book3.getId() + "/chapters/ch2.mp3", "audio/mpeg", 960, 7_680_000L, false));

        Audiobook pendingBook = new Audiobook(
                "Letters from Mandalay", "Htet Aung", "Thiri Win",
                "Collected travel essays and riverside stories narrated in studio stereo.",
                "History", "en", false, uploader.getId()
        );
        pendingBook.setStatus(BookStatus.PENDING_REVIEW);
        pendingBook.setCoverUrl("https://placehold.co/480x720/78350f/fef3c7?text=Mandalay");
        pendingBook.setTotalDurationSec(1400);
        pendingBook = audiobookRepository.save(pendingBook);

        chapterRepository.save(new Chapter(
                pendingBook.getId(), 1, "Chapter 1: Dawn Ferry",
                "books/" + pendingBook.getId() + "/chapters/ch1.mp3", "audio/mpeg", 1400, 11_200_000L, false));

        progressRepository.save(new PlaybackProgress(
                listener.getId(), book1.getId(), b1c1.getId(), 325, b1c1.getDurationSeconds(), false));
        favoriteRepository.save(new UserFavorite(listener.getId(), book1.getId()));
        favoriteRepository.save(new UserFavorite(vipUser.getId(), book2.getId()));

        reportRepository.save(new ContentReport(
                book1.getId(), b1c1.getId(), listener.getId(),
                "Audio volume dip", "Slight drop in narration volume around 04:10."
        ));

        auditService.recordSystem("system", "SYSTEM", "SEED_INITIALIZED", "PLATFORM", "dev",
                "Seeded demo accounts, VIP packages, audiobooks, progress, and moderation queue");
        log.info("Seeded Audiobook Platform dev data (admin@audiobook.local, mod@audiobook.local, studio@audiobook.local, vip@audiobook.local, user@audiobook.local)");
    }
}
