package com.kalyancomputers.portal.project;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findAllByOrderByCode();

    List<Project> findByEngineerIdAndArchivedFalseOrderByCode(Long engineerId);

    /** The lock makes changes to one project run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = :id")
    Optional<Project> findByIdForUpdate(Long id);

    /** Also locks the row of the year until the new project is saved. */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into project_numbers (project_year, last_number) values (:year, 1)
            on duplicate key update last_number = last_number + 1""")
    void takeNextNumber(int year);

    @Query(nativeQuery = true, value = "select last_number from project_numbers where project_year = :year")
    int lastNumber(int year);
}
