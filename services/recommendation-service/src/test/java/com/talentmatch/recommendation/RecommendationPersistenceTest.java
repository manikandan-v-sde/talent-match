package com.talentmatch.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

class RecommendationPersistenceTest {

    @Test
    void deletesAndFlushesThePreviousSetBeforeInsertingReplacements() {
        RecommendationRepository repository = mock(RecommendationRepository.class);
        RecommendationPersistence persistence = new RecommendationPersistence(repository, new ObjectMapper());

        persistence.replace(UUID.randomUUID(), List.of());

        InOrder order = inOrder(repository);
        order.verify(repository).deleteAllByUserId(org.mockito.ArgumentMatchers.any());
        order.verify(repository).flush();
        order.verify(repository).saveAll(List.of());
    }
}
