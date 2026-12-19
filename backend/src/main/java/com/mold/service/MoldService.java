package com.mold.service;

import com.mold.dto.MoldStatistics;
import com.mold.entity.Mold;
import com.mold.entity.Mold.MoldStatus;
import com.mold.exception.BusinessException;
import com.mold.exception.ResourceNotFoundException;
import com.mold.repository.MoldRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MoldService {

    private final MoldRepository moldRepository;

    public List<Mold> getAllMolds() {
        return moldRepository.findByOrderByOrderTimeDesc();
    }

    public Mold getMoldById(Long id) {
        return moldRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + id));
    }

    public Mold getMoldByCode(String moldCode) {
        return moldRepository.findByMoldCode(moldCode)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在: " + moldCode));
    }

    @Transactional
    public Mold createMold(Mold mold) {
        if (moldRepository.existsByMoldCode(mold.getMoldCode())) {
            throw new BusinessException("模具编号已存在: " + mold.getMoldCode());
        }
        if (mold.getStatus() == null) {
            mold.setStatus(MoldStatus.PENDING);
        }
        if (mold.getProgress() == null) {
            mold.setProgress(0);
        }
        if (mold.getPriority() == null) {
            mold.setPriority(1);
        }
        if (mold.getOrderTime() == null) {
            mold.setOrderTime(LocalDateTime.now());
        }
        return moldRepository.save(mold);
    }

    @Transactional
    public Mold updateMold(Long id, Mold moldDetails) {
        Mold mold = moldRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + id));

        if (moldDetails.getMoldCode() != null && !moldDetails.getMoldCode().equals(mold.getMoldCode())) {
            if (moldRepository.existsByMoldCode(moldDetails.getMoldCode())) {
                throw new BusinessException("模具编号已存在: " + moldDetails.getMoldCode());
            }
            mold.setMoldCode(moldDetails.getMoldCode());
        }
        if (moldDetails.getCustomerName() != null) {
            mold.setCustomerName(moldDetails.getCustomerName());
        }
        if (moldDetails.getProductName() != null) {
            mold.setProductName(moldDetails.getProductName());
        }
        if (moldDetails.getMoldType() != null) {
            mold.setMoldType(moldDetails.getMoldType());
        }
        if (moldDetails.getCavityCount() != null) {
            mold.setCavityCount(moldDetails.getCavityCount());
        }
        if (moldDetails.getManager() != null) {
            mold.setManager(moldDetails.getManager());
        }
        if (moldDetails.getDueDate() != null) {
            mold.setDueDate(moldDetails.getDueDate());
        }
        if (moldDetails.getBudgetCost() != null) {
            mold.setBudgetCost(moldDetails.getBudgetCost());
        }
        if (moldDetails.getPriority() != null) {
            mold.setPriority(moldDetails.getPriority());
        }
        if (moldDetails.getStatus() != null) {
            mold.setStatus(moldDetails.getStatus());
        }
        if (moldDetails.getProgress() != null) {
            if (moldDetails.getProgress() < 0 || moldDetails.getProgress() > 100) {
                throw new BusinessException("进度必须在0-100之间");
            }
            mold.setProgress(moldDetails.getProgress());
        }
        if (moldDetails.getOrderTime() != null) {
            mold.setOrderTime(moldDetails.getOrderTime());
        }
        if (moldDetails.getStartProductionTime() != null) {
            mold.setStartProductionTime(moldDetails.getStartProductionTime());
        }
        if (moldDetails.getCompletionTime() != null) {
            mold.setCompletionTime(moldDetails.getCompletionTime());
        }

        return moldRepository.save(mold);
    }

    @Transactional
    public void deleteMold(Long id) {
        Mold mold = moldRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + id));
        moldRepository.delete(mold);
    }

    public MoldStatistics getStatistics() {
        MoldStatistics stats = new MoldStatistics();
        stats.setTotalMolds(moldRepository.count());
        stats.setProcessingMolds(moldRepository.countByStatus(MoldStatus.PROCESSING));
        stats.setCompletedMolds(moldRepository.countByStatus(MoldStatus.COMPLETED));
        stats.setPendingMolds(moldRepository.countByStatus(MoldStatus.PENDING));
        return stats;
    }

    @Transactional
    public Mold startProduction(Long id) {
        Mold mold = moldRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + id));

        if (mold.getStatus() == MoldStatus.PROCESSING) {
            throw new BusinessException("模具已在生产中");
        }
        if (mold.getStatus() == MoldStatus.COMPLETED) {
            throw new BusinessException("模具已完成，无法开始生产");
        }

        mold.setStatus(MoldStatus.PROCESSING);
        if (mold.getStartProductionTime() == null) {
            mold.setStartProductionTime(LocalDateTime.now());
        }
        return moldRepository.save(mold);
    }

    @Transactional
    public Mold completeProduction(Long id) {
        Mold mold = moldRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + id));

        if (mold.getStatus() == MoldStatus.COMPLETED) {
            throw new BusinessException("模具已完成");
        }
        if (mold.getStatus() == MoldStatus.PENDING) {
            throw new BusinessException("模具未开始生产");
        }

        mold.setStatus(MoldStatus.COMPLETED);
        mold.setProgress(100);
        mold.setCompletionTime(LocalDateTime.now());
        return moldRepository.save(mold);
    }

    @Transactional
    public Mold updateProgress(Long id, Integer progress) {
        Mold mold = moldRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + id));

        if (progress == null || progress < 0 || progress > 100) {
            throw new BusinessException("进度必须在0-100之间");
        }

        mold.setProgress(progress);

        if (progress == 100 && mold.getStatus() != MoldStatus.COMPLETED) {
            mold.setStatus(MoldStatus.COMPLETED);
            if (mold.getStartProductionTime() == null) {
                mold.setStartProductionTime(LocalDateTime.now());
            }
            mold.setCompletionTime(LocalDateTime.now());
        } else if (progress > 0 && mold.getStatus() == MoldStatus.PENDING) {
            mold.setStatus(MoldStatus.PROCESSING);
            if (mold.getStartProductionTime() == null) {
                mold.setStartProductionTime(LocalDateTime.now());
            }
        }

        return moldRepository.save(mold);
    }
}
