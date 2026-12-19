package com.mold.repository;

import com.mold.entity.Process;
import com.mold.entity.Process.ProcessStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessRepository extends JpaRepository<Process, Long> {

    @Override
    @EntityGraph(attributePaths = "mold")
    List<Process> findAll();

    @Override
    @EntityGraph(attributePaths = "mold")
    Optional<Process> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Process p join fetch p.mold where p.id = :id")
    Optional<Process> findForUpdate(Long id);

    // 对同一机台串行校验和写入，即使该机台尚无工序也能锁住。
    @Modifying
    @Query(value = """
            INSERT INTO machine_schedule_lock (machine_code) VALUES (:machineCode)
            ON DUPLICATE KEY UPDATE machine_code = :machineCode
            """, nativeQuery = true)
    void lockMachine(String machineCode);

    @Query("""
            select p from Process p join fetch p.mold
            where upper(trim(p.machineCode)) = :machineCode
              and p.status <> COMPLETED
              and p.plannedStart < :end
              and (p.plannedEnd is null or p.plannedEnd > :start)
            order by p.plannedStart
            """)
    List<Process> findPotentialConflicts(String machineCode, LocalDateTime start, LocalDateTime end);

    @Query("""
            select p from Process p
            where upper(trim(p.machineCode)) in :machines
              and p.status in (PROCESSING, PAUSED)
            """)
    List<Process> findActiveOnMachines(List<String> machines);

    List<Process> findByMold_Id(Long moldId);

    @EntityGraph(attributePaths = "mold")
    @Query("select p from Process p where p.mold.id = :moldId order by p.createdAt, p.id")
    List<Process> findByMold_IdOrderByCreatedAtAsc(Long moldId);

    @EntityGraph(attributePaths = "mold")
    List<Process> findByMold_IdAndModuleType(Long moldId, Process.ModuleType moduleType);

    List<Process> findByStatus(ProcessStatus status);

    long countByMold_IdAndStatus(Long moldId, ProcessStatus status);
}
