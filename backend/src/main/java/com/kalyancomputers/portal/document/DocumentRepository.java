package com.kalyancomputers.portal.document;

import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByProjectIdOrderById(Long projectId);

    List<Document> findAllByOrderByIdDesc();

    boolean existsByProjectId(Long projectId);

    @Query("select distinct d.projectId from Document d")
    Set<Long> findProjectIds();
}
