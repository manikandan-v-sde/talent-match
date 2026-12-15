package com.talentmatch.configuration;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.time.Duration;
import java.util.Map;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String JOBS = "job-details";
    public static final String SKILLS = "skill-normalization";
    public static final String TITLES = "title-normalization";
    public static final String RECOMMENDATIONS = "recommendations";

    @Bean
    RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory, TalentMatchProperties properties) {
        GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer();
        RedisCacheConfiguration base = RedisCacheConfiguration.defaultCacheConfig()
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer))
                .disableCachingNullValues();
        Map<String, RedisCacheConfiguration> caches = Map.of(
                JOBS, base.entryTtl(Duration.ofMinutes(10)),
                SKILLS, base.entryTtl(Duration.ofHours(6)),
                TITLES, base.entryTtl(Duration.ofHours(6)),
                RECOMMENDATIONS, base.entryTtl(properties.recommendation().cacheTtl())
        );
        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(base.entryTtl(Duration.ofMinutes(10)))
                .withInitialCacheConfigurations(caches)
                .build();
    }
}
