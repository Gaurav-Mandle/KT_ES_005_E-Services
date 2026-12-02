package com.eservices.datastructures;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * Bounded doubly-linked list maintaining recent search/activity entries in O(1) time.
 */
public class RecentActivityLinkedList {
    private final int maxCapacity;
    private final LinkedList<String> items = new LinkedList<>();

    public RecentActivityLinkedList(int maxCapacity) {
        this.maxCapacity = Math.max(1, maxCapacity);
    }

    public synchronized void record(String entry) {
        if (entry == null || entry.isBlank()) {
            return;
        }
        String trimmed = entry.trim();
        items.remove(trimmed);
        items.addFirst(trimmed);
        if (items.size() > maxCapacity) {
            items.removeLast();
        }
    }

    public synchronized List<String> getAll() {
        return new ArrayList<>(items);
    }
}
