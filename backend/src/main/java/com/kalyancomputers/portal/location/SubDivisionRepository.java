package com.kalyancomputers.portal.location;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SubDivisionRepository extends JpaRepository<SubDivision, Long> {

    Optional<SubDivision> findByDivisionIdAndName(Long divisionId, String name);

    boolean existsByDivisionId(Long divisionId);
}
