package io.memoryvault.dto.vault;

import java.util.List;

public record AskVaultResponse(
        String answer,
        boolean generated,
        List<AskVaultSource> sources
) {
    public record AskVaultSource(
            Long id,
            String title,
            String url,
            String summary,
            String reason
    ) {
    }
}
