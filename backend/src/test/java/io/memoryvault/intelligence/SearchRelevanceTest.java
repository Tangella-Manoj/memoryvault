package io.memoryvault.intelligence;

import io.memoryvault.domain.User;
import io.memoryvault.domain.VaultItem;
import io.memoryvault.domain.enums.ContentType;
import io.memoryvault.domain.enums.EmotionalContext;
import io.memoryvault.domain.enums.ItemStatus;
import io.memoryvault.domain.enums.LifeContext;
import io.memoryvault.dto.vault.SearchResultItem;
import io.memoryvault.repository.UserRepository;
import io.memoryvault.repository.VaultItemRepository;
import io.memoryvault.service.VaultItemService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Search must rank by the query even when the vault has fewer than 20 items.
 * The old cold-start path ignored the query and returned newest items first.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SearchRelevanceTest {

    @Autowired
    private VaultItemService vaultItemService;

    @Autowired
    private VaultItemRepository vaultItemRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void search_withFewerThanTwentyItems_ranksQueryMatchFirst() {
        User user = userRepository.save(User.builder()
                .email("search-rel-" + System.nanoTime() + "@memoryvault.dev")
                .passwordHash("irrelevant")
                .displayName("Search User")
                .timezone("UTC")
                .build());

        vaultItemRepository.save(item(user, "https://spring.io/projects/spring-boot",
                "Spring Boot", "Level up your Java code"));
        vaultItemRepository.save(item(user, "https://developer.mozilla.org/en-US/docs/Web/JavaScript",
                "JavaScript | MDN", "JavaScript is a lightweight interpreted language"));
        vaultItemRepository.save(item(user, "https://example.com",
                "Example Domain", "This domain is for use in illustrative examples"));

        List<SearchResultItem> results = vaultItemService.search(user.getId(), "javascript");

        assertThat(results).isNotEmpty();
        assertThat(results.get(0).item().title()).containsIgnoringCase("JavaScript");
        assertThat(results.get(0).reason()).doesNotContain("not yet enough history");
    }

    private VaultItem item(User user, String url, String title, String summary) {
        return VaultItem.builder()
                .user(user)
                .url(url)
                .title(title)
                .summary(summary)
                .contentType(ContentType.ARTICLE)
                .status(ItemStatus.PROCESSED)
                .emotionalContext(EmotionalContext.NEUTRAL)
                .lifeContext(LifeContext.LEARNING)
                .importanceScore(BigDecimal.valueOf(0.6))
                .savedAt(Instant.now())
                .viewCount(0)
                .build();
    }
}
