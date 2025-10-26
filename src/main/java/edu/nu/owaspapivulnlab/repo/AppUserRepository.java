package edu.nu.owaspapivulnlab.repo;

import edu.nu.owaspapivulnlab.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    // ✅ Secure lookup by username
    Optional<AppUser> findByUsername(String username);

    // ⚠️ (For testing only) Vulnerable search method kept intentionally for API9 example
    @Query("SELECT u FROM AppUser u WHERE u.username LIKE %?1% OR u.email LIKE %?1%")
    List<AppUser> search(String q);
}
