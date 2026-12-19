package com.mold.dto;

import com.mold.entity.MaterialTransaction;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MoldMaterialCostSummary {
    private Long moldId;
    private String moldCode;
    private BigDecimal totalCost;
    private List<MaterialTransaction> transactions;
}
