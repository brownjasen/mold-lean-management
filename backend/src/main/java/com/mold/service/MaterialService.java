package com.mold.service;

import com.mold.dto.MaterialStatistics;
import com.mold.dto.MoldMaterialCostSummary;
import com.mold.entity.Material;
import com.mold.entity.MaterialTransaction;
import com.mold.entity.MaterialTransaction.TransactionType;
import com.mold.entity.Mold;
import com.mold.exception.BusinessException;
import com.mold.exception.ResourceNotFoundException;
import com.mold.repository.MaterialRepository;
import com.mold.repository.MaterialTransactionRepository;
import com.mold.repository.MoldRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MaterialService {

    private final MaterialRepository materialRepository;
    private final MaterialTransactionRepository transactionRepository;
    private final MoldRepository moldRepository;

    public List<Material> getAllMaterials() {
        return materialRepository.findAll();
    }

    public Material getMaterialById(Long id) {
        return materialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("物料不存在，id: " + id));
    }

    public Material getMaterialByCode(String code) {
        return materialRepository.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("物料不存在: " + code));
    }

    @Transactional
    public Material createMaterial(Material material) {
        if (materialRepository.existsByCode(material.getCode())) {
            throw new BusinessException("物料编号已存在: " + material.getCode());
        }
        if (material.getCurrentStock() == null) {
            material.setCurrentStock(0);
        }
        if (material.getSafetyStock() == null) {
            material.setSafetyStock(0);
        }
        if (material.getUnitPrice() == null) {
            material.setUnitPrice(BigDecimal.ZERO);
        }
        return materialRepository.save(material);
    }

    @Transactional
    public Material updateMaterial(Long id, Material materialDetails) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("物料不存在，id: " + id));

        if (materialDetails.getCode() != null && !materialDetails.getCode().equals(material.getCode())) {
            if (materialRepository.existsByCode(materialDetails.getCode())) {
                throw new BusinessException("物料编号已存在: " + materialDetails.getCode());
            }
            material.setCode(materialDetails.getCode());
        }
        material.setName(materialDetails.getName());
        material.setSpecification(materialDetails.getSpecification());
        material.setUnit(materialDetails.getUnit());
        if (materialDetails.getUnitPrice() != null) {
            material.setUnitPrice(materialDetails.getUnitPrice());
        }
        material.setSafetyStock(materialDetails.getSafetyStock());

        return materialRepository.save(material);
    }

    @Transactional
    public void deleteMaterial(Long id) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("物料不存在，id: " + id));
        materialRepository.delete(material);
    }

    public MaterialStatistics getStatistics() {
        MaterialStatistics stats = new MaterialStatistics();
        long total = materialRepository.count();
        long low = materialRepository.countByCurrentStockLessThanSafetyStock();
        stats.setTotalMaterials(total);
        stats.setLowStockCount(low);
        stats.setNormalStockCount(total - low);
        return stats;
    }

    @Transactional
    public Material inStock(Long id, Integer quantity, String remark) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("物料不存在，id: " + id));

        if (quantity == null || quantity <= 0) {
            throw new BusinessException("入库数量必须大于0");
        }

        int before = material.getCurrentStock();
        int after = before + quantity;
        material.setCurrentStock(after);
        Material saved = materialRepository.save(material);

        recordTransaction(saved, TransactionType.IN, quantity, before, after, remark, null);
        return saved;
    }

    @Transactional
    public Material outStock(Long id, Integer quantity, String remark) {
        return outStock(id, quantity, remark, null);
    }

    @Transactional
    public Material outStock(Long id, Integer quantity, String remark, Long moldId) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("物料不存在，id: " + id));

        if (quantity == null || quantity <= 0) {
            throw new BusinessException("出库数量必须大于0");
        }

        int before = material.getCurrentStock();
        if (before < quantity) {
            throw new BusinessException("库存不足，当前库存: " + before);
        }

        Mold mold = null;
        if (moldId != null) {
            mold = moldRepository.findById(moldId)
                    .orElseThrow(() -> new ResourceNotFoundException("关联模具不存在，id: " + moldId));
        }

        int after = before - quantity;
        material.setCurrentStock(after);
        Material saved = materialRepository.save(material);

        recordTransaction(saved, TransactionType.OUT, quantity, before, after, remark, mold);
        return saved;
    }

    public List<Material> searchMaterials(String keyword) {
        return materialRepository.findByCodeContainingOrNameContaining(keyword, keyword);
    }

    public List<MaterialTransaction> getTransactionsByMaterialId(Long materialId) {
        return transactionRepository.findByMaterialIdOrderByCreatedAtDesc(materialId);
    }

    public List<MaterialTransaction> getRecentTransactions() {
        return transactionRepository.findTop50ByOrderByCreatedAtDesc();
    }

    public MoldMaterialCostSummary getMoldMaterialCost(Long moldId) {
        Mold mold = moldRepository.findById(moldId)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + moldId));

        List<MaterialTransaction> list = transactionRepository.findByMoldIdOrderByCreatedAtDesc(moldId);
        BigDecimal totalCost = list.stream()
                .filter(tx -> tx.getType() == TransactionType.OUT && tx.getTotalCost() != null)
                .map(MaterialTransaction::getTotalCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new MoldMaterialCostSummary(mold.getId(), mold.getMoldCode(), totalCost, list);
    }

    private void recordTransaction(
            Material material,
            TransactionType type,
            Integer quantity,
            Integer beforeStock,
            Integer afterStock,
            String remark,
            Mold mold) {
        BigDecimal unitPrice = material.getUnitPrice() != null ? material.getUnitPrice() : BigDecimal.ZERO;
        BigDecimal totalCost = unitPrice.multiply(BigDecimal.valueOf(quantity));

        MaterialTransaction tx = new MaterialTransaction();
        tx.setMaterialId(material.getId());
        tx.setMaterialCode(material.getCode());
        tx.setMaterialName(material.getName());
        if (mold != null) {
            tx.setMoldId(mold.getId());
            tx.setMoldCode(mold.getMoldCode());
        }
        tx.setType(type);
        tx.setQuantity(quantity);
        tx.setUnitPrice(unitPrice);
        tx.setTotalCost(totalCost);
        tx.setBeforeStock(beforeStock);
        tx.setAfterStock(afterStock);
        tx.setRemark(remark);
        transactionRepository.save(tx);
    }
}
