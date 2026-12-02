package com.eservices.datastructures;

import com.eservices.model.ServiceItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Max-Heap (PriorityQueue) ranking services by average rating (descending),
 * rating count (descending), and cost (ascending).
 */
public class TopRatedPriorityQueue {
    private static final Comparator<ServiceItem> RANK_COMPARATOR = (a, b) -> {
        int cmp = Double.compare(b.getAvgRating(), a.getAvgRating());
        if (cmp != 0) return cmp;
        cmp = Integer.compare(b.getRatingCount(), a.getRatingCount());
        if (cmp != 0) return cmp;
        return Double.compare(a.getCost(), b.getCost());
    };

    private final PriorityQueue<ServiceItem> maxHeap = new PriorityQueue<>(RANK_COMPARATOR);

    public synchronized void rebuild(List<ServiceItem> services) {
        maxHeap.clear();
        maxHeap.addAll(services);
    }

    public synchronized List<ServiceItem> getTopN(int n, String categoryName) {
        PriorityQueue<ServiceItem> copy = new PriorityQueue<>(maxHeap);
        List<ServiceItem> result = new ArrayList<>();
        while (!copy.isEmpty() && result.size() < n) {
            ServiceItem item = copy.poll();
            if (categoryName == null || categoryName.isBlank()
                    || (item.getCategoryName() != null && item.getCategoryName().equalsIgnoreCase(categoryName.trim()))) {
                result.add(item);
            }
        }
        return result;
    }
}
