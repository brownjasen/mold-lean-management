package com.mold.repository;

import com.mold.entity.Blueprint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BlueprintRepository extends JpaRepository<Blueprint, Long> {

    List<Blueprint> findByMold_Id(Long moldId);

    List<Blueprint> findByMold_IdOrderByCreatedAtDesc(Long moldId);

    List<Blueprint> findByMold_IdAndVersion(Long moldId, String version);
}
