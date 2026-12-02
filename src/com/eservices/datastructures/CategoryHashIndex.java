package com.eservices.datastructures;

import com.eservices.model.ServiceItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;

/**
 * Multi-index data structure combining HashMap inverted indexes (category, location)
 * with a TreeMap (Red-Black BST) for fast O(log N) cost-range filtering.
 */
public class CategoryHashIndex {
    private final Map<String, List<ServiceItem>> byCategory = new HashMap<>();
    private final Map<String, List<ServiceItem>> byLocation = new HashMap<>();
    private final TreeMap<Double, List<ServiceItem>> byCost = new TreeMap<>();
    private final Map<Integer, ServiceItem> byId = new HashMap<>();

    public synchronized void rebuild(List<ServiceItem> services) {
        byCategory.clear();
        byLocation.clear();
        byCost.clear();
        byId.clear();
        for (ServiceItem item : services) {
            indexItem(item);
        }
    }

    private void indexItem(ServiceItem item) {
        byId.put(item.getId(), item);
        if (item.getCategoryName() != null) {
            byCategory.computeIfAbsent(item.getCategoryName().toLowerCase(), k -> new ArrayList<>()).add(item);
        }
        if (item.getLocation() != null) {
            byLocation.computeIfAbsent(item.getLocation().toLowerCase(), k -> new ArrayList<>()).add(item);
        }
        byCost.computeIfAbsent(item.getCost(), k -> new ArrayList<>()).add(item);
    }

    public synchronized ServiceItem getById(int id) {
        return byId.get(id);
    }

    public synchronized List<ServiceItem> filter(String category, String location, Double minCost, Double maxCost, String qualityTier) {
        Set<ServiceItem> candidates = null;

        if (category != null && !category.isBlank()) {
            candidates = new LinkedHashSet<>(byCategory.getOrDefault(category.trim().toLowerCase(), List.of()));
        }

        if (location != null && !location.isBlank()) {
            String locKey = location.trim().toLowerCase();
            List<ServiceItem> locMatches = byLocation.getOrDefault(locKey, List.of());
            if (candidates == null) {
                candidates = new LinkedHashSet<>(locMatches);
            } else {
                candidates.retainAll(locMatches);
            }
        }

        if (minCost != null || maxCost != null) {
            double low = minCost != null ? minCost : 0.0;
            double high = maxCost != null ? maxCost : Double.MAX_VALUE;
            if (low > high) {
                return List.of();
            }
            NavigableMap<Double, List<ServiceItem>> range = byCost.subMap(low, true, high, true);
            List<ServiceItem> costMatches = new ArrayList<>();
            for (List<ServiceItem> bucket : range.values()) {
                costMatches.addAll(bucket);
            }
            if (candidates == null) {
                candidates = new LinkedHashSet<>(costMatches);
            } else {
                candidates.retainAll(costMatches);
            }
        }

        List<ServiceItem> base = (candidates != null) ? new ArrayList<>(candidates) : new ArrayList<>(byId.values());
        if (qualityTier != null && !qualityTier.isBlank()) {
            String tier = qualityTier.trim().toUpperCase();
            base.removeIf(item -> item.getQualityTier() == null || !item.getQualityTier().name().equals(tier));
        }
        return base;
    }
}
