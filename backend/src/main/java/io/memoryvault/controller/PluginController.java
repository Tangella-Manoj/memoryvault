package io.memoryvault.controller;

import io.memoryvault.domain.UserIntegration;
import io.memoryvault.domain.enums.IntegrationPlatform;
import io.memoryvault.domain.enums.ItemSource;
import io.memoryvault.dto.ApiResponse;
import io.memoryvault.dto.plugin.PluginInfoResponse;
import io.memoryvault.dto.plugin.PluginTestResponse;
import io.memoryvault.dto.plugin.PluginToggleRequest;
import io.memoryvault.repository.UserIntegrationRepository;
import io.memoryvault.repository.VaultItemRepository;
import io.memoryvault.security.SecurityUtil;
import io.memoryvault.service.youtube.YouTubeSyncService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Lists the integrations this deployment actually implements. Counts come from the
 * caller's own vault rows — never invented demo stats.
 */
@RestController
@RequestMapping("/api/plugins")
public class PluginController {

    private final UserIntegrationRepository userIntegrationRepository;
    private final VaultItemRepository vaultItemRepository;
    private final YouTubeSyncService youTubeSyncService;

    public PluginController(
            UserIntegrationRepository userIntegrationRepository,
            VaultItemRepository vaultItemRepository,
            YouTubeSyncService youTubeSyncService
    ) {
        this.userIntegrationRepository = userIntegrationRepository;
        this.vaultItemRepository = vaultItemRepository;
        this.youTubeSyncService = youTubeSyncService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<PluginInfoResponse>>> getPlugins() {
        Long userId = SecurityUtil.currentUserId();
        UserIntegration youtube = userIntegrationRepository
                .findByUserIdAndPlatform(userId, IntegrationPlatform.YOUTUBE)
                .orElse(null);
        boolean ytConnected = youtube != null;
        boolean ytEnabled = youtube != null && youtube.isSyncEnabled();
        long ytCount = vaultItemRepository.countByUserIdAndSource(userId, ItemSource.YOUTUBE);
        long emailCount = vaultItemRepository.countByUserIdAndSource(userId, ItemSource.EMAIL);
        long chromeCount = vaultItemRepository.countByUserIdAndSource(userId, ItemSource.CHROME_EXTENSION);

        List<PluginInfoResponse> plugins = List.of(
                new PluginInfoResponse(
                        "youtube",
                        "YouTube sync",
                        "INGESTION",
                        "Connect a Google account to import liked videos and Watch Later every 6 hours.",
                        "1.0.0",
                        "MemoryVault",
                        ytEnabled,
                        ytConnected,
                        "PlaySquare",
                        List.of("OAuth 2.0", "Liked videos", "Watch Later"),
                        Map.of("frequency", "6h"),
                        youtube != null ? youtube.getLastSyncedAt() : null,
                        Map.of("videosSaved", ytCount, "connected", ytConnected)
                ),
                new PluginInfoResponse(
                        "email",
                        "Email to vault",
                        "INGESTION",
                        "Forward a message to your personal vault address and every real URL in it is saved.",
                        "1.0.0",
                        "MemoryVault",
                        true,
                        true,
                        "Mail",
                        List.of("Inbound SMTP", "Mailgun webhook"),
                        Map.of(),
                        null,
                        Map.of("itemsSaved", emailCount)
                ),
                new PluginInfoResponse(
                        "chrome",
                        "Chrome extension",
                        "SURFACE",
                        "Save the current page, capture a selection, and surface matching vault items on search engines.",
                        "1.0.0",
                        "MemoryVault",
                        true,
                        true,
                        "Globe",
                        List.of("Quick save", "Selection save", "Search overlay"),
                        Map.of(),
                        null,
                        Map.of("itemsSaved", chromeCount)
                )
        );

        return ResponseEntity.ok(ApiResponse.success(plugins, "Plugins retrieved successfully"));
    }

    @PostMapping("/{pluginId}/toggle")
    public ResponseEntity<ApiResponse<PluginInfoResponse>> togglePlugin(
            @PathVariable String pluginId,
            @RequestBody PluginToggleRequest request
    ) {
        Long userId = SecurityUtil.currentUserId();
        if (!"youtube".equalsIgnoreCase(pluginId)) {
            throw new io.memoryvault.exception.ApiException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "PLUGIN_NOT_TOGGLEABLE",
                    "Only YouTube sync can be enabled or disabled");
        }

        UserIntegration ui = userIntegrationRepository
                .findByUserIdAndPlatform(userId, IntegrationPlatform.YOUTUBE)
                .orElseThrow(() -> new io.memoryvault.exception.ApiException(
                        org.springframework.http.HttpStatus.BAD_REQUEST,
                        "YOUTUBE_NOT_CONNECTED",
                        "Connect YouTube before changing auto-sync"));
        ui.setSyncEnabled(request.enabled());
        userIntegrationRepository.save(ui);

        return ResponseEntity.ok(ApiResponse.success(
                new PluginInfoResponse(
                        "youtube",
                        "YouTube sync",
                        "INGESTION",
                        "Connect a Google account to import liked videos and Watch Later every 6 hours.",
                        "1.0.0",
                        "MemoryVault",
                        ui.isSyncEnabled(),
                        true,
                        "PlaySquare",
                        List.of("OAuth 2.0"),
                        request.settings() != null ? request.settings() : Map.of(),
                        ui.getLastSyncedAt(),
                        Map.of("connected", true)
                ),
                "Plugin status updated"
        ));
    }

    @PostMapping("/{pluginId}/test")
    public ResponseEntity<ApiResponse<PluginTestResponse>> testPlugin(@PathVariable String pluginId) {
        Long userId = SecurityUtil.currentUserId();
        boolean ok = switch (pluginId.toLowerCase()) {
            case "youtube" -> userIntegrationRepository
                    .findByUserIdAndPlatform(userId, IntegrationPlatform.YOUTUBE)
                    .isPresent();
            case "email", "chrome" -> true;
            default -> false;
        };
        String message = ok
                ? pluginId + " is available for this account"
                : pluginId + " is not connected";
        return ResponseEntity.ok(ApiResponse.success(
                new PluginTestResponse(ok, message, Instant.now()),
                ok ? "Connection test succeeded" : "Connection test failed"
        ));
    }

    @PostMapping("/{pluginId}/sync")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerSync(@PathVariable String pluginId) {
        Long userId = SecurityUtil.currentUserId();
        if (!"youtube".equalsIgnoreCase(pluginId)) {
            throw new io.memoryvault.exception.ApiException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "PLUGIN_SYNC_UNSUPPORTED",
                    "Only YouTube sync can be triggered from this endpoint");
        }
        int created;
        try {
            created = youTubeSyncService.syncUser(userId);
        } catch (IllegalStateException ex) {
            throw new io.memoryvault.exception.ApiException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "YOUTUBE_SYNC_FAILED",
                    ex.getMessage());
        }
        return ResponseEntity.ok(ApiResponse.success(
                Map.of(
                        "pluginId", "youtube",
                        "synced", true,
                        "itemsProcessed", created,
                        "timestamp", Instant.now().toString()
                ),
                "Sync triggered successfully"
        ));
    }
}
