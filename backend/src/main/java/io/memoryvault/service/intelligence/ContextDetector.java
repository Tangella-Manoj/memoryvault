package io.memoryvault.service.intelligence;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.memoryvault.domain.Tag;
import io.memoryvault.domain.VaultItem;
import io.memoryvault.domain.enums.EmotionalContext;
import io.memoryvault.domain.enums.LifeContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ranks vault items for resurfacing and search.
 *
 * Resurfacing with an empty query still uses a cold-start recency+importance score below
 * {@link #COLD_START_THRESHOLD} items, because there is no query to match against.
 * Search always scores against the query — keyword overlap from the first saved item,
 * plus cosine similarity once embeddings exist — so a visitor can save three links and
 * immediately find the right one.
 */
@Service
public class ContextDetector {

    private static final Logger log = LoggerFactory.getLogger(ContextDetector.class);

    /** Below this many total items for a user, resurfacing falls back to the cold-start path. */
    public static final int COLD_START_THRESHOLD = 20;

    private final ContextKeywordDetector contextKeywordDetector;
    private final AIService aiService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ContextDetector(ContextKeywordDetector contextKeywordDetector, AIService aiService) {
        this.contextKeywordDetector = contextKeywordDetector;
        this.aiService = aiService;
    }

    /**
     * Ranks candidates for resurfacing. Below {@link #COLD_START_THRESHOLD} this ignores
     * the (usually empty) query and scores by recency + importance. Search must call
     * {@link #rankForSearch} instead.
     */
    public List<ScoredVaultItem> rank(String query, List<VaultItem> candidates, int totalUserItemCount) {
        boolean coldStart = totalUserItemCount < COLD_START_THRESHOLD;

        if (coldStart) {
            return candidates.stream()
                    .map(item -> new ScoredVaultItem(item, coldStartScore(item), "Recently saved, not yet enough history for smart matching"))
                    .sorted(Comparator.comparingDouble(ScoredVaultItem::score).reversed())
                    .collect(Collectors.toList());
        }

        Optional<List<Float>> queryEmbedding = aiService.generateEmbedding(query);

        EmotionalContext queryEmotional = contextKeywordDetector.detectEmotional(query);
        LifeContext queryLife = contextKeywordDetector.detectLife(query);
        Set<String> queryTokens = tokenize(query);

        return candidates.stream()
                .map(item -> scoreItem(item, queryEmbedding, queryTokens, queryEmotional, queryLife))
                .sorted(Comparator.comparingDouble(ScoredVaultItem::score).reversed())
                .collect(Collectors.toList());
    }

    private ScoredVaultItem scoreItem(VaultItem item, Optional<List<Float>> queryEmbedding,
                                       Set<String> queryTokens, EmotionalContext queryEmotional, LifeContext queryLife) {
        Optional<List<Float>> itemEmbedding = parseEmbedding(item);

        if (queryEmbedding.isPresent() && itemEmbedding.isPresent()) {
            double similarity = CosineSimilarity.of(queryEmbedding.get(), itemEmbedding.get());
            int percentage = (int) Math.round(similarity * 100);
            String reason = percentage + "% related to your search";
            return new ScoredVaultItem(item, similarity, reason);
        }

        return keywordFallbackScore(item, queryTokens, queryEmotional, queryLife);
    }

    private ScoredVaultItem keywordFallbackScore(VaultItem item, Set<String> queryTokens,
                                                  EmotionalContext queryEmotional, LifeContext queryLife) {
        double textScore = jaccardSimilarity(queryTokens, itemTokens(item)) * 0.4;

        double emotionalScore = item.getEmotionalContext() == queryEmotional ? 0.3 : 0.0;
        double lifeScore = item.getLifeContext() == queryLife ? 0.3 : 0.0;

        double score = textScore + emotionalScore + lifeScore;
        String reason = buildReason(textScore, emotionalScore, lifeScore, item);

        return new ScoredVaultItem(item, score, reason);
    }

    private String buildReason(double textScore, double emotionalScore, double lifeScore, VaultItem item) {
        if (emotionalScore > 0 && lifeScore > 0) {
            return "Matches your " + item.getEmotionalContext().name().toLowerCase() + " mood and " + item.getLifeContext().name().toLowerCase() + " focus";
        }
        if (lifeScore > 0) {
            return "Relevant to " + item.getLifeContext().name().toLowerCase();
        }
        if (emotionalScore > 0) {
            return "Matches your current " + item.getEmotionalContext().name().toLowerCase() + " mood";
        }
        if (textScore > 0) {
            return "Similar content to your search";
        }
        return "Weak match";
    }

    /**
     * Query-aware ranking used by vault search and the Chrome overlay. Always matches
     * against the query, regardless of vault size. Hybrid score:
     * keyword overlap (title/url/summary/tags) plus cosine similarity when both the
     * query and the item have embeddings.
     */
    public List<ScoredVaultItem> rankForSearch(String query, List<VaultItem> candidates) {
        Optional<List<Float>> queryEmbedding = (query == null || query.isBlank())
                ? Optional.empty()
                : aiService.generateEmbedding(query);

        EmotionalContext queryEmotional = contextKeywordDetector.detectEmotional(query);
        LifeContext queryLife = contextKeywordDetector.detectLife(query);
        Set<String> queryTokens = tokenize(query);
        String normalizedQuery = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();

        return candidates.stream()
                .map(item -> scoreSearchItem(item, queryEmbedding, queryTokens, normalizedQuery, queryEmotional, queryLife))
                .sorted(Comparator.comparingDouble(ScoredVaultItem::score).reversed())
                .collect(Collectors.toList());
    }

    private ScoredVaultItem scoreSearchItem(VaultItem item, Optional<List<Float>> queryEmbedding,
                                            Set<String> queryTokens, String normalizedQuery,
                                            EmotionalContext queryEmotional, LifeContext queryLife) {
        double keyword = keywordScore(item, queryTokens, normalizedQuery, queryEmotional, queryLife);
        Optional<List<Float>> itemEmbedding = parseEmbedding(item);

        if (queryEmbedding.isPresent() && itemEmbedding.isPresent()) {
            double similarity = Math.max(0.0, CosineSimilarity.of(queryEmbedding.get(), itemEmbedding.get()));
            double hybrid = (similarity * 0.60) + (keyword * 0.40);
            int percentage = (int) Math.round(similarity * 100);
            String reason = keyword >= 0.45
                    ? "Keyword match, " + percentage + "% semantically related"
                    : percentage + "% related to your search";
            return new ScoredVaultItem(item, hybrid, reason);
        }

        return new ScoredVaultItem(item, keyword, keywordReason(item, keyword, queryTokens, normalizedQuery));
    }

    private double keywordScore(VaultItem item, Set<String> queryTokens, String normalizedQuery,
                                EmotionalContext queryEmotional, LifeContext queryLife) {
        String haystack = searchableText(item);
        double phrase = (!normalizedQuery.isBlank() && haystack.contains(normalizedQuery)) ? 1.0 : 0.0;

        Set<String> itemTokens = itemTokens(item);
        double overlap = tokenOverlap(queryTokens, itemTokens);
        double jaccard = jaccardSimilarity(queryTokens, itemTokens);

        double titleBoost = 0.0;
        if (item.getTitle() != null && !normalizedQuery.isBlank()
                && item.getTitle().toLowerCase(Locale.ROOT).contains(normalizedQuery)) {
            titleBoost = 0.25;
        }

        double emotionalScore = item.getEmotionalContext() == queryEmotional && queryEmotional != EmotionalContext.NEUTRAL ? 0.08 : 0.0;
        double lifeScore = item.getLifeContext() == queryLife && queryLife != LifeContext.OTHER ? 0.08 : 0.0;

        double score = Math.max(phrase, (overlap * 0.70) + (jaccard * 0.30)) + titleBoost + emotionalScore + lifeScore;
        return Math.min(1.0, score);
    }

    private String keywordReason(VaultItem item, double keyword, Set<String> queryTokens, String normalizedQuery) {
        if (item.getTitle() != null && !normalizedQuery.isBlank()
                && item.getTitle().toLowerCase(Locale.ROOT).contains(normalizedQuery)) {
            return "Title matches your search";
        }
        if (!queryTokens.isEmpty() && tokenOverlap(queryTokens, itemTokens(item)) > 0) {
            return "Matches words in this saved item";
        }
        if (keyword > 0) {
            return "Related to your search";
        }
        return "Weak match";
    }

    private double tokenOverlap(Set<String> queryTokens, Set<String> itemTokens) {
        if (queryTokens.isEmpty() || itemTokens.isEmpty()) {
            return 0.0;
        }
        long hits = queryTokens.stream().filter(itemTokens::contains).count();
        return (double) hits / queryTokens.size();
    }

    private String searchableText(VaultItem item) {
        StringBuilder sb = new StringBuilder();
        if (item.getTitle() != null) sb.append(item.getTitle()).append(' ');
        if (item.getSummary() != null) sb.append(item.getSummary()).append(' ');
        if (item.getUrl() != null) sb.append(item.getUrl()).append(' ');
        if (item.getTags() != null) {
            for (Tag tag : item.getTags()) {
                sb.append(tag.getName()).append(' ');
            }
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private Optional<List<Float>> parseEmbedding(VaultItem item) {
        if (item.getEmbedding() == null || item.getEmbedding().isBlank()) {
            return Optional.empty();
        }
        try {
            List<Float> vector = objectMapper.readerForListOf(Float.class).readValue(item.getEmbedding());
            return vector.isEmpty() ? Optional.empty() : Optional.of(vector);
        } catch (Exception ex) {
            log.warn("Failed to parse stored embedding for vault item {}: {}", item.getId(), ex.getMessage());
            return Optional.empty();
        }
    }

    private double coldStartScore(VaultItem item) {
        double importance = item.getImportanceScore() != null ? item.getImportanceScore().doubleValue() : 0.0;
        long daysAgo = Duration.between(item.getSavedAt(), Instant.now()).toDays();
        double recency = Math.exp(-0.05 * daysAgo);
        return importance * 0.5 + recency * 0.5;
    }

    private double jaccardSimilarity(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        Set<String> intersection = new HashSet<>(a);
        intersection.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return union.isEmpty() ? 0.0 : (double) intersection.size() / union.size();
    }

    private Set<String> itemTokens(VaultItem item) {
        return tokenize(searchableText(item));
    }

    private Set<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
                .filter(t -> t.length() > 2)
                .collect(Collectors.toSet());
    }
}
