package com.kalyancomputers.portal.sharing;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface DocumentLinkRepository extends JpaRepository<DocumentLink, Long> {

    List<DocumentLink> findAllByOrderByIdDesc();

    Optional<DocumentLink> findByTokenHash(String tokenHash);

    /** Returns 0 if the link was already revoked. */
    @Modifying
    @Query("update DocumentLink l set l.revokedAt = :now where l.id = :id and l.revokedAt is null")
    int revoke(Long id, Instant now);

    /** Counted by the database, so that two openings at the same moment both count. */
    @Modifying
    @Transactional
    @Query("update DocumentLink l set l.timesOpened = l.timesOpened + 1, l.lastOpenedAt = :now where l.id = :id")
    void countOpening(Long id, Instant now);
}
