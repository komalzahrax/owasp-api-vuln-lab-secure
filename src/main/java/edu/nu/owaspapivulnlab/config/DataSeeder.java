package edu.nu.owaspapivulnlab.config;

import edu.nu.owaspapivulnlab.model.AppUser;
import edu.nu.owaspapivulnlab.repo.AppUserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner initDatabase(AppUserRepository users) {
        return args -> {
            if (users.count() == 0) {
                BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

                AppUser alice = new AppUser();
                alice.setUsername("alice");
                alice.setPassword(encoder.encode("alice123")); // 🔒 hashed password
                alice.setRole("USER");
                alice.setAdmin(false);
                users.save(alice);

                AppUser bob = new AppUser();
                bob.setUsername("bob");
                bob.setPassword(encoder.encode("bob123")); // 🔒 hashed password
                bob.setRole("ADMIN");
                bob.setAdmin(true);
                users.save(bob);

                System.out.println("✅ Seeded users with BCrypt-hashed passwords.");
            }
        };
    }
}
