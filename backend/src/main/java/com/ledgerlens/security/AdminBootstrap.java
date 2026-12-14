package com.ledgerlens.security;

import com.ledgerlens.config.LedgerLensProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from ADMIN_USERNAME / ADMIN_PASSWORD if it does not exist yet. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LedgerLensProperties props;

    public AdminBootstrap(AppUserRepository users, PasswordEncoder passwordEncoder, LedgerLensProperties props) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        String username = props.security().bootstrapAdminUsername();
        String password = props.security().bootstrapAdminPassword();
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return;
        }
        if (!users.existsByUsername(username)) {
            users.save(new AppUser(username, passwordEncoder.encode(password), Role.ADMIN));
            log.info("Created bootstrap admin '{}'", username);
        }
    }
}
