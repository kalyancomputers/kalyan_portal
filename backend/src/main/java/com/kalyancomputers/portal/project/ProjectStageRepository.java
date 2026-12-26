package com.kalyancomputers.portal.project;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface ProjectStageRepository extends JpaRepository<ProjectStage, Long> {

    List<ProjectStage> findByProjectIdIn(Collection<Long> projectIds);
}
