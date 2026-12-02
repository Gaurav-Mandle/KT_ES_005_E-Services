package com.eservices.datastructures;

import com.eservices.model.ServiceItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Prefix Trie for fast O(L + K) autocomplete and prefix-based service search
 * across service titles, provider names, and category names.
 */
public class ServiceTrie {
    private static class TrieNode {
        Map<Character, TrieNode> children = new HashMap<>();
        Set<Integer> serviceIds = new LinkedHashSet<>();
    }

    private final TrieNode root = new TrieNode();
    private final Map<Integer, ServiceItem> serviceLookup = new HashMap<>();

    public synchronized void rebuild(List<ServiceItem> services) {
        root.children.clear();
        root.serviceIds.clear();
        serviceLookup.clear();
        for (ServiceItem item : services) {
            insert(item);
        }
    }

    public synchronized void insert(ServiceItem item) {
        serviceLookup.put(item.getId(), item);
        indexText(item.getTitle(), item.getId());
        indexText(item.getProviderName(), item.getId());
        if (item.getCategoryName() != null) {
            indexText(item.getCategoryName(), item.getId());
        }
    }

    private void indexText(String text, int serviceId) {
        if (text == null || text.isBlank()) {
            return;
        }
        String normalized = text.toLowerCase().trim();
        // Index full phrase and each individual word so prefix search matches any word
        insertWord(normalized, serviceId);
        for (String token : normalized.split("\\s+")) {
            if (!token.isEmpty()) {
                insertWord(token, serviceId);
            }
        }
    }

    private void insertWord(String word, int serviceId) {
        TrieNode current = root;
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            current = current.children.computeIfAbsent(ch, c -> new TrieNode());
            current.serviceIds.add(serviceId);
        }
    }

    public synchronized List<ServiceItem> searchByPrefix(String prefix, int limit) {
        List<ServiceItem> results = new ArrayList<>();
        if (prefix == null || prefix.isBlank()) {
            return results;
        }
        String normalized = prefix.toLowerCase().trim();
        TrieNode current = root;
        for (int i = 0; i < normalized.length(); i++) {
            current = current.children.get(normalized.charAt(i));
            if (current == null) {
                return results;
            }
        }
        for (Integer id : current.serviceIds) {
            ServiceItem item = serviceLookup.get(id);
            if (item != null) {
                results.add(item);
                if (results.size() >= limit) {
                    break;
                }
            }
        }
        return results;
    }
}
