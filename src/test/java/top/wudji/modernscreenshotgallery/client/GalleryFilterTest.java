package top.wudji.modernscreenshotgallery.client;

import org.junit.jupiter.api.Test;
import top.wudji.modernscreenshotgallery.library.CaptureInfo;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GalleryFilterTest {
    private static final LocalDate TODAY = LocalDate.of(2024, 3, 31);

    private Photo photo(String name, LocalDate modified) {
        long time = modified.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        return new Photo(Path.of(name + ".png"), time, 1, CaptureInfo.EMPTY);
    }

    private List<Photo> filter(GalleryFilter.Range range, List<Photo> photos) {
        return new GalleryFilter(range, GalleryFilter.Sort.LATEST).apply(photos, TODAY, Set.of());
    }

    @Test
    void usesTheShownDateForFilteringAndOrdering() {
        var today = photo("2024-03-31_00.00.00", TODAY.minusYears(3));
        var yesterday = photo("2024-03-30_23.59.59", TODAY);
        var renamed = photo("renamed", TODAY.minusDays(6));
        var older = photo("older", TODAY.minusDays(7));
        var tomorrow = photo("tomorrow", TODAY.plusDays(1));
        var photos = List.of(older, yesterday, renamed, today, tomorrow);
        assertEquals(List.of(today), filter(GalleryFilter.Range.TODAY, photos));
        assertEquals(List.of(today, yesterday, renamed), filter(GalleryFilter.Range.SEVEN_DAYS, photos));
        assertEquals(List.of(tomorrow, today, yesterday, renamed, older), filter(GalleryFilter.Range.ALL_TIME, photos));
    }

    @Test
    void calendarPeriodsIncludeTheBoundaryAndRespectFavorites() {
        var month = photo("month", LocalDate.of(2024, 2, 29));
        var earlier = photo("earlier", LocalDate.of(2024, 2, 28));
        var halfYear = photo("half", LocalDate.of(2023, 9, 30));
        var old = photo("old", LocalDate.of(2023, 9, 29));
        var photos = List.of(old, earlier, halfYear, month);
        assertEquals(List.of(month), filter(GalleryFilter.Range.ONE_MONTH, photos));
        assertEquals(List.of(month, earlier, halfYear), filter(GalleryFilter.Range.SIX_MONTHS, photos));
        var favorites = new GalleryFilter(GalleryFilter.Range.SIX_MONTHS, GalleryFilter.Sort.FAVORITES);
        assertEquals(List.of(earlier), favorites.apply(photos, TODAY, Set.of(earlier.name(), old.name())));
    }
}
