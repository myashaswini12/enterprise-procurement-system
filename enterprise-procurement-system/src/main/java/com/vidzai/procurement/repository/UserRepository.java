package com.vidzai.procurement.repository;

import com.vidzai.procurement.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

/** Spring Data writes the SQL for us: save(), findById(), findAll(), delete() are built in. */
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    List<User> findByRole(Role role);
}
