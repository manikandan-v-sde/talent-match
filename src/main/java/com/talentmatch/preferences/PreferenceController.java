package com.talentmatch.preferences;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/preferences")
public class PreferenceController {

    private final PreferenceService preferences;

    public PreferenceController(PreferenceService preferences) {
        this.preferences = preferences;
    }

    @GetMapping
    public PreferenceService.PreferenceResponse get() {
        return preferences.get();
    }

    @PutMapping
    public PreferenceService.PreferenceResponse replace(@Valid @RequestBody PreferenceService.PreferenceRequest request) {
        return preferences.replace(request);
    }

    @PutMapping("/locations")
    public PreferenceService.PreferenceResponse locations(@Valid @RequestBody PreferenceService.LocationListRequest request) {
        return preferences.replaceLocations(request.locations());
    }

    @PutMapping("/titles")
    public PreferenceService.PreferenceResponse titles(@Valid @RequestBody PreferenceService.TitleListRequest request) {
        return preferences.replaceTitles(request.titles());
    }

    @PutMapping("/skills")
    public PreferenceService.PreferenceResponse skills(@Valid @RequestBody PreferenceService.SkillNameListRequest request) {
        return preferences.replaceSkills(request.skills());
    }
}
