package edu.nu.owaspapivulnlab.repo;

import edu.nu.owaspapivulnlab.model.Account;
import edu.nu.owaspapivulnlab.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    /**
     * Finds all accounts owned by the given user.
     *
     * @param owner the user who owns the account(s)
     * @return list of accounts belonging to that owner
     */
    List<Account> findByOwner(AppUser owner);
}
