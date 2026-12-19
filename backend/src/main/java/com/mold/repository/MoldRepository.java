package com.mold.repository;

import com.mold.entity.Mold;
import com.mold.entity.Mold.MoldStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MoldRepository extends JpaRepository<Mold, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Mold m where m.id = :id")
    java.util.Optional<Mold> findForUpdate(Long id);

    List<Mold> findByStatus(MoldStatus status);

    List<Mold> findByOrderByOrderTimeDesc();

    @Query("SELECT m FROM Mold m LEFT JOIN FETCH m.processes WHERE m.id = :id")
    Mold findByIdWithProcesses(Long id);

    @Query("SELECT m FROM Mold m LEFT JOIN FETCH m.blueprints WHERE m.id = :id")
    Mold findByIdWithBlueprints(Long id);

    @Query("SELECT m FROM Mold m LEFT JOIN FETCH m.processes LEFT JOIN FETCH m.blueprints WHERE m.id = :id")
    Mold findByIdWithAll(Long id);

    boolean existsByMoldCode(String moldCode);

    java.util.Optional<Mold> findByMoldCode(String moldCode);

    long countByStatus(MoldStatus status);
}
