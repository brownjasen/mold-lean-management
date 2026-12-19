package com.mold.repository;

import com.mold.entity.MaterialTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MaterialTransactionRepository extends JpaRepository<MaterialTransaction, Long> {

    List<MaterialTransaction> findByMaterialIdOrderByCreatedAtDesc(Long materialId);

    List<MaterialTransaction> findByMoldIdOrderByCreatedAtDesc(Long moldId);

    List<MaterialTransaction> findTop50ByOrderByCreatedAtDesc();
}
