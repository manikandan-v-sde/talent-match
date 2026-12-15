package com.talentmatch.ingestion;

import com.talentmatch.common.text.TextNormalizer;
import com.talentmatch.common.text.TitleDictionary;
import com.talentmatch.configuration.CacheConfig;
import com.talentmatch.resume.SkillDictionary;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class NormalizationService {

    @Cacheable(cacheNames = CacheConfig.TITLES, key = "#raw")
    public String title(String raw) {
        return TitleDictionary.canonical(raw);
    }

    @Cacheable(cacheNames = CacheConfig.SKILLS, key = "#raw")
    public String skill(String raw) {
        return SkillDictionary.normalize(raw)
                .map(skill -> skill.normalizedName())
                .orElseGet(() -> TextNormalizer.skillKey(raw));
    }
}
