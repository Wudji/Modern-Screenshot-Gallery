package top.wudji.modernscreenshotgallery.client;

import top.wudji.modernscreenshotgallery.library.Photo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

record GalleryFilter(Range range, Sort sort) {
    enum Range {
        ALL_TIME, TODAY, SEVEN_DAYS, ONE_MONTH, SIX_MONTHS
    }

    enum Sort {
        LATEST, OLDEST, ALPHABETICAL, FAVORITES
    }

    private record Entry(Photo photo, LocalDateTime taken) {
    }

    List<Photo> apply(List<Photo> photos, LocalDate today, Set<String> favorites) {
        LocalDate start = switch (range) {
            case ALL_TIME -> LocalDate.MIN;
            case TODAY -> today;
            case SEVEN_DAYS -> today.minusDays(6);
            case ONE_MONTH -> today.minusMonths(1);
            case SIX_MONTHS -> today.minusMonths(6);
        };
        var entries = new ArrayList<Entry>();
        for (Photo photo : photos) {
            if (Thread.currentThread().isInterrupted()) {
                return List.of();
            }
            if (sort == Sort.FAVORITES && !favorites.contains(photo.name())) {
                continue;
            }
            // Parse each filename once, even when a large gallery needs sorting.
            LocalDateTime taken = photo.taken();
            LocalDate date = taken.toLocalDate();
            if (range == Range.ALL_TIME || (!date.isBefore(start) && !date.isAfter(today))) {
                entries.add(new Entry(photo, taken));
            }
        }
        Comparator<Entry> order = switch (sort) {
            case LATEST, FAVORITES -> Comparator.comparing(Entry::taken).reversed();
            case OLDEST -> Comparator.comparing(Entry::taken);
            case ALPHABETICAL -> Comparator.comparing(entry -> entry.photo().name(), String.CASE_INSENSITIVE_ORDER);
        };
        entries.sort(order.thenComparing(entry -> entry.photo().name()));
        return entries.stream().map(Entry::photo).toList();
    }
}
