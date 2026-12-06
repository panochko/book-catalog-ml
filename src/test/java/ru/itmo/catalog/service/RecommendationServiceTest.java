package ru.itmo.catalog.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import ru.itmo.catalog.domain.InteractionType;
import ru.itmo.catalog.domain.Variant;
import ru.itmo.catalog.dto.BookResponse;
import ru.itmo.catalog.dto.HistoryEvent;
import ru.itmo.catalog.dto.RecommendationResponse;
import ru.itmo.catalog.dto.ScoredBook;
import ru.itmo.catalog.ml.MlClient;
import ru.itmo.catalog.ml.MlUnavailableException;
import ru.itmo.catalog.repository.InteractionRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    private static final String USER = "u1";

    @Mock
    private InteractionRepository interactions;
    @Mock
    private ExperimentService experiments;
    @Mock
    private BookService books;
    @Mock
    private MlClient ml;

    private RecommendationService service;

    @BeforeEach
    void setUp() {
        service = new RecommendationService(interactions, experiments, books, ml);
    }

    private static ScoredBook book(long id) {
        return new ScoredBook(new BookResponse(id, "t" + id, "a", null, null, null, null, BigDecimal.TEN, 1), null);
    }

    private void history(HistoryEvent... events) {
        when(interactions.recentHistory(eq(USER), any(Pageable.class))).thenReturn(List.of(events));
    }

    @Test
    void userWithoutHistoryGetsPopularBooksAndIsNotEnrolled() {
        history();
        when(interactions.popularBookIds(any(Pageable.class))).thenReturn(List.of(5L, 6L));
        when(books.unscored(List.of(5L, 6L))).thenReturn(List.of(book(5), book(6)));

        RecommendationResponse response = service.recommend(USER, 2);

        assertThat(response.variant()).isNull();
        assertThat(response.personalized()).isFalse();
        assertThat(response.items()).hasSize(2);
        verifyNoInteractions(experiments, ml);
    }

    @Test
    void controlGroupGetsPopularBooksWithoutSeenOnes() {
        history(new HistoryEvent(1L, InteractionType.LIKE, Instant.now()));
        when(experiments.assign(USER)).thenReturn(Variant.CONTROL);
        when(interactions.popularBookIds(any(Pageable.class))).thenReturn(List.of(1L, 2L, 3L));
        when(books.unscored(List.of(2L, 3L))).thenReturn(List.of(book(2), book(3)));

        RecommendationResponse response = service.recommend(USER, 2);

        assertThat(response.variant()).isEqualTo(Variant.CONTROL);
        assertThat(response.personalized()).isFalse();
        verify(experiments).recordExposure(USER, Variant.CONTROL);
        verifyNoInteractions(ml);
    }

    @Test
    void treatmentGroupGetsPersonalRecommendations() {
        history(new HistoryEvent(1L, InteractionType.PURCHASE, Instant.now().minus(2, ChronoUnit.DAYS)));
        when(experiments.assign(USER)).thenReturn(Variant.TREATMENT);
        List<MlClient.Hit> hits = List.of(new MlClient.Hit(7, 0.9));
        when(ml.recommend(anyList(), anyInt())).thenReturn(hits);
        when(books.scored(hits)).thenReturn(List.of(new ScoredBook(book(7).book(), 0.9)));

        RecommendationResponse response = service.recommend(USER, 5);

        assertThat(response.variant()).isEqualTo(Variant.TREATMENT);
        assertThat(response.personalized()).isTrue();
        assertThat(response.items()).hasSize(1);
        verify(experiments).recordExposure(USER, Variant.TREATMENT);
    }

    @Test
    void historyIsSentToMlWithEventNamesAndAge() {
        history(new HistoryEvent(1L, InteractionType.PURCHASE, Instant.now().minus(2, ChronoUnit.DAYS)));
        when(experiments.assign(USER)).thenReturn(Variant.TREATMENT);
        when(ml.recommend(anyList(), anyInt())).thenReturn(List.of());
        when(interactions.popularBookIds(any(Pageable.class))).thenReturn(List.of());
        when(books.scored(List.of())).thenReturn(List.of());
        when(books.unscored(List.of())).thenReturn(List.of());

        service.recommend(USER, 5);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MlClient.HistoryItem>> captor = ArgumentCaptor.forClass(List.class);
        verify(ml).recommend(captor.capture(), eq(5));
        MlClient.HistoryItem item = captor.getValue().get(0);
        assertThat(item.bookId()).isEqualTo(1L);
        assertThat(item.event()).isEqualTo("purchase");
        assertThat(item.ageDays()).isBetween(1.99, 2.01);
    }

    @Test
    void treatmentFallsBackToPopularWhenMlIsDown() {
        history(new HistoryEvent(1L, InteractionType.VIEW, Instant.now()));
        when(experiments.assign(USER)).thenReturn(Variant.TREATMENT);
        when(ml.recommend(anyList(), anyInt())).thenThrow(new MlUnavailableException("down", null));
        when(interactions.popularBookIds(any(Pageable.class))).thenReturn(List.of(2L));
        when(books.unscored(List.of(2L))).thenReturn(List.of(book(2)));

        RecommendationResponse response = service.recommend(USER, 1);

        assertThat(response.variant()).isEqualTo(Variant.TREATMENT);
        assertThat(response.personalized()).isFalse();
        assertThat(response.items()).hasSize(1);
        verify(experiments).recordExposure(USER, Variant.TREATMENT);
    }
}
