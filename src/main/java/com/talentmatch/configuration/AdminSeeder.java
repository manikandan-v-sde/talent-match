package com.talentmatch.configuration;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateProfileRepository;
import com.talentmatch.preferences.JobPreference;
import com.talentmatch.preferences.JobPreferenceRepository;
import com.talentmatch.user.Role;
import com.talentmatch.user.User;
import com.talentmatch.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);
    private final TalentMatchProperties properties;
    private final UserRepository users;
    private final CandidateProfileRepository profiles;
    private final JobPreferenceRepository preferences;
    private final PasswordEncoder passwordEncoder;

    public AdminSeeder(TalentMatchProperties properties, UserRepository users, CandidateProfileRepository profiles,
                       JobPreferenceRepository preferences, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.users = users;
        this.profiles = profiles;
        this.preferences = preferences;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        String email = properties.admin().email();
        String password = properties.admin().password();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }
        if (password.length() < 8) {
            log.warn("Skipping admin bootstrap because the password is shorter than 8 characters");
            return;
        }
        if (users.existsByEmailIgnoreCase(email)) {
            return;
        }
        User admin = User.register(email, passwordEncoder.encode(password), "TalentMatch Admin");
        admin.setRole(Role.ADMIN);
        admin = users.save(admin);
        CandidateProfile profile = profiles.save(CandidateProfile.forUser(admin));
        preferences.save(JobPreference.forCandidate(profile));
        log.info("Bootstrapped admin account {}", admin.getEmail());
    }
}
