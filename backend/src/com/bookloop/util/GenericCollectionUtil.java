package com.bookloop.util;

import com.bookloop.interfaces.Displayable;
import com.bookloop.interfaces.Searchable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

// Bounded generics, wildcards, and Collections utility helpers for catalog and UI lists.
public final class GenericCollectionUtil {

    private GenericCollectionUtil() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated.");
    }

    // Generic container holding a single page of items along with paging metadata.
    public static class PagedResult<T> {
        private final List<T> items;
        private final int page;
        private final int pageSize;
        private final int totalItems;
        private final int totalPages;

        public PagedResult(List<? extends T> items, int page, int pageSize, int totalItems) {
            this.items = Collections.unmodifiableList(new ArrayList<>(items));
            this.page = page;
            this.pageSize = pageSize;
            this.totalItems = totalItems;
            this.totalPages = (pageSize > 0 && totalItems > 0)
                    ? (int) Math.ceil((double) totalItems / pageSize)
                    : 1;
        }

        public List<T> getItems() {
            return items;
        }

        public int getPage() {
            return page;
        }

        public int getPageSize() {
            return pageSize;
        }

        public int getTotalItems() {
            return totalItems;
        }

        public int getTotalPages() {
            return totalPages;
        }

        public boolean hasNext() {
            return page < totalPages;
        }

        public boolean hasPrevious() {
            return page > 1;
        }
    }

    public static void displayAll(List<? extends Displayable> items) {
        if (items == null || items.isEmpty()) {
            System.out.println("No items to display.");
            return;
        }
        for (Displayable item : items) {
            if (item != null) {
                item.displayDetails();
            }
        }
    }

    public static <T extends Searchable> List<T> filterByKeyword(List<? extends T> items, String keyword) {
        List<T> matches = new ArrayList<>();
        if (items == null) return matches;
        for (T item : items) {
            if (item != null && item.matchesKeyword(keyword)) {
                matches.add(item);
            }
        }
        return matches;
    }

    public static <T> List<T> filterByPredicate(List<? extends T> items, Predicate<? super T> predicate) {
        List<T> matches = new ArrayList<>();
        if (items == null || predicate == null) return matches;
        for (T item : items) {
            if (item != null && predicate.test(item)) {
                matches.add(item);
            }
        }
        return matches;
    }

    public static <T> PagedResult<T> paginate(List<? extends T> items, int page, int pageSize) {
        if (items == null || items.isEmpty()) {
            return new PagedResult<>(Collections.emptyList(), 1, Math.max(1, pageSize), 0);
        }
        int safePageSize = Math.max(1, pageSize);
        int totalPages = (int) Math.ceil((double) items.size() / safePageSize);
        int safePage = Math.max(1, Math.min(page, totalPages));
        int fromIndex = (safePage - 1) * safePageSize;
        int toIndex = Math.min(fromIndex + safePageSize, items.size());

        return new PagedResult<>(items.subList(fromIndex, toIndex), safePage, safePageSize, items.size());
    }

    public static <T> Optional<T> findMin(List<? extends T> items, Comparator<? super T> comparator) {
        if (items == null || items.isEmpty() || comparator == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(Collections.min(items, comparator));
    }

    public static <T> Optional<T> findMax(List<? extends T> items, Comparator<? super T> comparator) {
        if (items == null || items.isEmpty() || comparator == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(Collections.max(items, comparator));
    }

    public static int countFrequency(Collection<?> items, Object target) {
        if (items == null) return 0;
        return Collections.frequency(items, target);
    }

    public static <T> List<T> reversedCopy(List<? extends T> items) {
        if (items == null) return Collections.emptyList();
        List<T> copy = new ArrayList<>(items);
        Collections.reverse(copy);
        return copy;
    }

    public static <T> int binarySearchSorted(List<? extends Comparable<? super T>> sortedItems, T key) {
        if (sortedItems == null || key == null) return -1;
        return Collections.binarySearch(sortedItems, key);
    }
}
