package com.talentmatch.recommendation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.security.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class RecommendationPersistence {

    private final RecommendationRepository recommendations;
    private final ObjectMapper objectMapper;

    public RecommendationPersistence(RecommendationRepository recommendations, ObjectMapper objectMapper) {
        this.recommendations = recommendations;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public List<RecommendationService.RecommendationResponse> replace(
            UUID userId, List<RecommendationService.RecommendationResponse> responses) {
        recommendations.deleteAllByUserId(userId);
        recommendations.flush();
        List<RecommendationRecord> records = responses.stream()
                .map(response -> RecommendationRecord.create(
                        response.id(), userId, response.jobId(), response.score(), write(response), Instant.now()))
                .toList();
        recommendations.saveAll(records);
        return List.copyOf(responses);
    }

    @Transactional(readOnly = true)
    public List<RecommendationService.RecommendationResponse> list(UUID userId) {
        return recommendations.findAllByUserIdOrderByScoreDesc(userId).stream()
                .map(record -> read(record.getResponseJson()))
                .toList();
    }

    @Transactional(readOnly = true)
    public RecommendationService.RecommendationResponse get(UUID userId, UUID id) {
        RecommendationRecord record = recommendations.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ApiException.notFound("Recommendation was not found"));
        return read(record.getResponseJson());
    }

    private String write(RecommendationService.RecommendationResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Recommendation response could not be stored", ex);
        }
    }

    private RecommendationService.RecommendationResponse read(String json) {
        try {
            return objectMapper.readValue(json, RecommendationService.RecommendationResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored recommendation response could not be read", ex);
        }
    }
}
