package com.flowplan.repository;

import com.flowplan.model.UserAccount;
import java.util.Optional;

public interface UserRepository {

    Optional<UserAccount> findById(String id);

    Optional<UserAccount> findByEmail(String normalizedEmail);

    UserAccount save(UserAccount user);
}
