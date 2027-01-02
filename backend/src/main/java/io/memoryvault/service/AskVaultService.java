package io.memoryvault.service;

import io.memoryvault.dto.vault.AskVaultResponse;
import io.memoryvault.dto.vault.SearchResultItem;
import io.memoryvault.service.intelligence.AIService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Retrieval-augmented "ask your vault": search first, then answer from those hits.
 * When the AI provider is unavailable the answer is extractive — the top sources'
 * titles and summaries — so the endpoint still works in tests and offline.
 */
@Service
public class AskVaultService {

    private final VaultItemService vaultItemService;
    private final AIService aiService;

    public AskVaultService(VaultItemService vaultItemService, AIService aiService) {
        this.vaultItemService = vaultItemService;
        this.aiService = aiService;
    }

    @Transactional(readOnly = true)
    public AskVaultResponse ask(Long userId, String question) {
        List<SearchResultItem> hits = vaultItemService.search(userId, question).stream()
                .limit(5)
                .toList();

        List<AskVaultResponse.AskVaultSource> sources = hits.stream()
                .map(hit -> new AskVaultResponse.AskVaultSource(
                        hit.item().id(),
                        hit.item().title() != null ? hit.item().title() : hit.item().url(),
                        hit.item().url(),
                        hit.item().summary(),
                        hit.reason()
                ))
                .toList();

        if (sources.isEmpty()) {
            return new AskVaultResponse(
                    "Nothing in your vault matched that question yet. Save a few related links and try again.",
                    false,
                    List.of()
            );
        }

        String grounded = IntStream.range(0, sources.size())
                .mapToObj(i -> {
                    var source = sources.get(i);
                    return "[" + (i + 1) + "] " + source.title() + " — " + source.url()
                            + (source.summary() != null ? "\n" + source.summary() : "");
                })
                .collect(Collectors.joining("\n\n"));

        var generated = aiService.generateAnswer(question, grounded);
        if (generated.isPresent()) {
            return new AskVaultResponse(generated.get(), true, sources);
        }

        String extractive = "Here is what your vault already has on this:\n"
                + sources.stream()
                .map(source -> "• " + source.title()
                        + (source.summary() != null ? " — " + truncate(source.summary(), 180) : ""))
                .collect(Collectors.joining("\n"));
        return new AskVaultResponse(extractive, false, sources);
    }

    private String truncate(String text, int max) {
        return text.length() > max ? text.substring(0, max) + "…" : text;
    }
}
