package io.memoryvault.controller;

import io.memoryvault.dto.ApiResponse;
import io.memoryvault.dto.vault.AskVaultRequest;
import io.memoryvault.dto.vault.AskVaultResponse;
import io.memoryvault.dto.vault.SaveVaultItemRequest;
import io.memoryvault.dto.vault.SearchResultItem;
import io.memoryvault.dto.vault.VaultItemResponse;
import io.memoryvault.exception.ApiException;
import io.memoryvault.security.SecurityUtil;
import io.memoryvault.service.AskVaultService;
import io.memoryvault.service.VaultItemService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@RestController
@RequestMapping("/api/vault")
@Validated
public class VaultItemController {

    private final VaultItemService vaultItemService;
    private final AskVaultService askVaultService;

    public VaultItemController(VaultItemService vaultItemService, AskVaultService askVaultService) {
        this.vaultItemService = vaultItemService;
        this.askVaultService = askVaultService;
    }

    @GetMapping
    public ApiResponse<io.memoryvault.dto.vault.PagedResponse<VaultItemResponse>> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "24") @Min(1) @Max(100) int size
    ) {
        Long userId = SecurityUtil.currentUserId();
        return ApiResponse.success(vaultItemService.list(userId, page, size), "Vault items");
    }

    @PostMapping("/save")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<VaultItemResponse> save(@Valid @RequestBody SaveVaultItemRequest request) {
        Long userId = SecurityUtil.currentUserId();
        return ApiResponse.success(vaultItemService.save(userId, request), "Item saved");
    }

    @GetMapping("/{id}")
    public ApiResponse<VaultItemResponse> getById(@PathVariable Long id) {
        Long userId = SecurityUtil.currentUserId();
        return ApiResponse.success(vaultItemService.getById(userId, id), "Item retrieved");
    }

    @PostMapping("/ask")
    public ApiResponse<AskVaultResponse> ask(@Valid @RequestBody AskVaultRequest request) {
        Long userId = SecurityUtil.currentUserId();
        return ApiResponse.success(askVaultService.ask(userId, request.question()), "Vault answer");
    }

    @GetMapping("/search")
    public ApiResponse<List<SearchResultItem>> search(@RequestParam("q") String query) {
        if (query == null || query.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BLANK_QUERY", "q must not be empty");
        }
        Long userId = SecurityUtil.currentUserId();
        return ApiResponse.success(vaultItemService.search(userId, query), "Search results");
    }

    @GetMapping("/resurface")
    public ApiResponse<List<SearchResultItem>> resurface(@RequestParam(defaultValue = "10") int limit) {
        Long userId = SecurityUtil.currentUserId();
        return ApiResponse.success(vaultItemService.resurfaceFeed(userId, limit), "Resurfacing feed");
    }

    @PostMapping("/{id}/rediscover")
    public ApiResponse<VaultItemResponse> rediscover(@PathVariable Long id) {
        Long userId = SecurityUtil.currentUserId();
        return ApiResponse.success(vaultItemService.markRediscovered(userId, id), "Marked as rediscovered");
    }

    @GetMapping("/forgotten")
    public ApiResponse<List<VaultItemResponse>> forgotten() {
        Long userId = SecurityUtil.currentUserId();
        return ApiResponse.success(vaultItemService.forgottenGems(userId), "Forgotten gems");
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        Long userId = SecurityUtil.currentUserId();
        vaultItemService.delete(userId, id);
    }
}
