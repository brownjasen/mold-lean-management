package com.mold.service;

import com.mold.entity.Material;
import com.mold.entity.MaterialTransaction;
import com.mold.entity.MaterialTransaction.TransactionType;
import com.mold.exception.BusinessException;
import com.mold.repository.MaterialRepository;
import com.mold.repository.MaterialTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    @InjectMocks
    private MaterialService materialService;

    private Material material;

    @BeforeEach
    void setUp() {
        material = new Material();
        material.setId(1L);
        material.setCode("MAT-001");
        material.setName("P20模具钢");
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
    void outStock_decrementsStockAndPersistsTransaction() {
        when(materialRepository.findById(1L)).thenReturn(Optional.of(material));
        when(materialRepository.save(any(Material.class))).thenAnswer(inv -> inv.getArgument(0));

        Material updated = materialService.outStock(1L, 8, "车间领料");

        assertEquals(12, updated.getCurrentStock());

        ArgumentCaptor<MaterialTransaction> txCaptor = ArgumentCaptor.forClass(MaterialTransaction.class);
        verify(transactionRepository).save(txCaptor.capture());
        MaterialTransaction tx = txCaptor.getValue();
        assertEquals(TransactionType.OUT, tx.getType());
        assertEquals(8, tx.getQuantity());
        assertEquals(20, tx.getBeforeStock());
        assertEquals(12, tx.getAfterStock());
        assertEquals("车间领料", tx.getRemark());
    }
}
