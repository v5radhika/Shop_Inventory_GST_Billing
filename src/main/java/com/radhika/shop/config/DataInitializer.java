package com.radhika.shop.config;

import com.radhika.shop.domain.Role;
import com.radhika.shop.domain.User;
import com.radhika.shop.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first OWNER account from environment configuration if it does not exist. */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String ownerEmail;
    private final String ownerPassword;

    public DataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder,
                           @Value("${owner.email}") String ownerEmail,
                           @Value("${owner.password}") String ownerPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.ownerEmail = ownerEmail;
        this.ownerPassword = ownerPassword;
    }

    @Override
    public void run(String... args) {
        if (userRepository.existsByEmail(ownerEmail)) {
            return;
        }
        User owner = new User();
        owner.setName("Shop Owner");
        owner.setEmail(ownerEmail);
        owner.setPassword(passwordEncoder.encode(ownerPassword));
        owner.setRole(Role.OWNER);
        userRepository.save(owner);
        log.info("Created initial owner account {}", ownerEmail);
    }
}
