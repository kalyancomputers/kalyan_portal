package com.kalyancomputers.portal.user;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface OfficerAreaRepository extends JpaRepository<OfficerArea, Long> {

    List<OfficerArea> findByUserId(Long userId);

    @Modifying
    @Query("delete from OfficerArea a where a.userId = :userId")
    void deleteAllOf(Long userId);
}
