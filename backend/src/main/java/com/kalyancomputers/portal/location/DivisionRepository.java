package com.kalyancomputers.portal.location;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface DivisionRepository extends JpaRepository<Division, Long> {

    Optional<Division> findByName(String name);
}
