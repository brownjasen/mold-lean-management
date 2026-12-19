package com.mold.repository;

import com.mold.entity.TrialRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrialRecordRepository extends JpaRepository<TrialRecord, Long> {
    List<TrialRecord> findByMoldIdOrderByTrialDateDescCreatedAtDesc(Long moldId);
}
