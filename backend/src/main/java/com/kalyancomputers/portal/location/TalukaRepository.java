package com.kalyancomputers.portal.location;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface TalukaRepository extends JpaRepository<Taluka, Long> {

    Optional<Taluka> findBySubDivisionIdAndName(Long subDivisionId, String name);

    boolean existsBySubDivisionId(Long subDivisionId);
}
