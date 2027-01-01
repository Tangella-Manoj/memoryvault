package io.memoryvault.dto.vault;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskVaultRequest(
        @NotBlank @Size(max = 500) String question
) {
}
