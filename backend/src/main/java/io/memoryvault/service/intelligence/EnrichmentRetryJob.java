package io.memoryvault.service.intelligence;

import io.memoryvault.domain.VaultItem;
import io.memoryvault.domain.enums.ItemStatus;
import io.memoryvault.repository.VaultItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Re-runs enrichment for items stuck in PROCESSING (async listener never fired, process
 * restarted mid-fetch) and retries recent FAILED items once the network is healthy again.
 */
@Component
public class EnrichmentRetryJob {

    private static final Logger log = LoggerFactory.getLogger(EnrichmentRetryJob.class);

    private final VaultItemRepository vaultItemRepository;
    private final ContentIntelligenceService contentIntelligenceService;

    public EnrichmentRetryJob(
            VaultItemRepository vaultItemRepository,
            ContentIntelligenceService contentIntelligenceService
    ) {
        this.vaultItemRepository = vaultItemRepository;
        this.contentIntelligenceService = contentIntelligenceService;
    }

    @Scheduled(fixedDelay = 120_000, initialDelay = 45_000)
    public void retryStuckItems() {
        Instant cutoff = Instant.now().minus(2, ChronoUnit.MINUTES);
        retry(vaultItemRepository.findByStatus(ItemStatus.PROCESSING), cutoff, "PROCESSING");
        retry(vaultItemRepository.findByStatus(ItemStatus.FAILED), cutoff, "FAILED");
    }

    private void retry(List<VaultItem> items, Instant cutoff, String label) {
        int retried = 0;
        for (VaultItem item : items) {
            if (item.getSavedAt() != null && item.getSavedAt().isAfter(cutoff)) {
                continue;
            }
            contentIntelligenceService.enrich(item.getId());
            retried++;
            if (retried >= 20) {
                break;
            }
        }
        if (retried > 0) {
            log.info("Enrichment retry: reprocessed {} {} items", retried, label);
        }
    }
}
