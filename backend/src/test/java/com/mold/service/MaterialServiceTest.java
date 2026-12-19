package com.mold.service;

import com.mold.dto.MoldMaterialCostSummary;
import com.mold.entity.Material;
import com.mold.entity.MaterialTransaction;
import com.mold.entity.MaterialTransaction.TransactionType;
import com.mold.entity.Mold;
import com.mold.exception.BusinessException;
import com.mold.repository.MaterialRepository;
import com.mold.repository.MaterialTransactionRepository;
import com.mold.repository.MoldRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MaterialServiceTest {

    @Mock
    private MaterialRepository materialRepository;

    @Mock
    private MaterialTransactionRepository transactionRepository;

    @Mock
    private MoldRepository moldRepository;

    @InjectMocks
    private MaterialService materialService;

    private Material material;

    @BeforeEach
    void setUp() {
        material = new Material();
        material.setId(1L);
        material.setCode("MAT-001");
        material.setName("P20模具钢");
        material.setUnitPrice(new BigDecimal("120.00"));
        material.setCurrentStock(20);
        material.setSafetyStock(10);
    }

    @Test
    void inStock_updatesStockAndPersistsTransaction() {
        when(materialRepository.findById(1L)).thenReturn(Optional.of(material));
        when(materialRepository.save(any(Material.class))).thenAnswer(inv -> inv.getArgument(0));

        Material updated = materialService.inStock(1L, 15, "采购入库");

        assertEquals(35, updated.getCurrentStock());

        ArgumentCaptor<MaterialTransaction> txCaptor = ArgumentCaptor.forClass(MaterialTransaction.class);
        verify(transactionRepository).save(txCaptor.capture());
        MaterialTransaction tx = txCaptor.getValue();
        assertEquals(TransactionType.IN, tx.getType());
        assertEquals(15, tx.getQuantity());
        assertEquals(20, tx.getBeforeStock());
        assertEquals(35, tx.getAfterStock());
        assertEquals("采购入库", tx.getRemark());
    }

    @Test
    void outStock_throwsWhenInsufficientStock() {
        when(materialRepository.findById(1L)).thenReturn(Optional.of(material));

        assertThrows(BusinessException.class, () -> materialService.outStock(1L, 50, "领料"));
        verify(materialRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void outStock_withMoldIdCalculatesCostAndBindsMold() {
        Mold mold = new Mold();
        mold.setId(7L);
        mold.setMoldCode("MD-2026-007");

        when(materialRepository.findById(1L)).thenReturn(Optional.of(material));
        when(moldRepository.findById(7L)).thenReturn(Optional.of(mold));
        when(materialRepository.save(any(Material.class))).thenAnswer(inv -> inv.getArgument(0));

        Material updated = materialService.outStock(1L, 5, "模架用钢", 7L);
        assertEquals(15, updated.getCurrentStock());

        ArgumentCaptor<MaterialTransaction> txCaptor = ArgumentCaptor.forClass(MaterialTransaction.class);
        verify(transactionRepository).save(txCaptor.capture());
        MaterialTransaction tx = txCaptor.getValue();
        assertEquals(7L, tx.getMoldId());
        assertEquals("MD-2026-007", tx.getMoldCode());
        assertEquals(new BigDecimal("600.00"), tx.getTotalCost());
    }

    @Test
    void getMoldMaterialCost_sumsOutboundCosts() {
        Mold mold = new Mold();
        mold.setId(7L);
        mold.setMoldCode("MD-2026-007");

        MaterialTransaction tx1 = new MaterialTransaction();
        tx1.setType(TransactionType.OUT);
        tx1.setTotalCost(new BigDecimal("600.00"));

        MaterialTransaction tx2 = new MaterialTransaction();
        tx2.setType(TransactionType.OUT);
        tx2.setTotalCost(new BigDecimal("250.50"));

        when(moldRepository.findById(7L)).thenReturn(Optional.of(mold));
        when(transactionRepository.findByMoldIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(tx1, tx2));

        MoldMaterialCostSummary summary = materialService.getMoldMaterialCost(7L);
        assertEquals(new BigDecimal("850.50"), summary.getTotalCost());
        assertEquals(2, summary.getTransactions().size());
    }
}
