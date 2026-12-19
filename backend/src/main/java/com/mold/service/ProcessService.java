package com.mold.service;

import com.mold.dto.ProcessRequest;
import com.mold.entity.Mold;
import com.mold.entity.Mold.MoldStatus;
import com.mold.entity.Process;
import com.mold.entity.Process.ModuleType;
import com.mold.entity.Process.ProcessStatus;
import com.mold.exception.BusinessException;
import com.mold.exception.ResourceNotFoundException;
import com.mold.repository.MoldRepository;
import com.mold.repository.ProcessRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProcessService {

    private final ProcessRepository processRepository;
    private final MoldRepository moldRepository;

    public List<Process> getProcessesByMoldId(Long moldId) {
        return processRepository.findByMoldIdOrderByCreatedAtAsc(moldId);
    }

    public List<Process> getProcessesByMoldIdAndModule(Long moldId, ModuleType moduleType) {
        return processRepository.findByMoldIdAndModuleType(moldId, moduleType);
    }

    public Process getProcessById(Long id) {
        return processRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));
    }

    @Transactional
    public Process createProcess(ProcessRequest request) {
        Mold mold = moldRepository.findById(request.getMoldId())
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + request.getMoldId()));

        Process process = new Process();
        process.setMold(mold);
        process.setName(request.getName());
        process.setModuleType(request.getModuleType());
        process.setOperator(request.getOperator());
        ProcessStatus status = request.getStatus() != null ? request.getStatus() : ProcessStatus.PENDING;
        process.setStatus(status);
        if (status == ProcessStatus.PROCESSING) {
            process.setStartTime(LocalDateTime.now());
        } else if (status == ProcessStatus.COMPLETED) {
            LocalDateTime now = LocalDateTime.now();
            process.setStartTime(now);
            process.setEndTime(now);
        }

        Process saved = processRepository.save(process);
        recalculateMoldProgress(mold.getId());
        return saved;
    }

    @Transactional
    public Process updateProcess(Long id, ProcessRequest request) {
        Process process = processRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));

        process.setName(request.getName());
        process.setModuleType(request.getModuleType());
        process.setOperator(request.getOperator());

        if (request.getStatus() != null && request.getStatus() != process.getStatus()) {
            ProcessStatus newStatus = request.getStatus();
            process.setStatus(newStatus);
            if (newStatus == ProcessStatus.PENDING) {
                process.setStartTime(null);
                process.setEndTime(null);
            } else if (newStatus == ProcessStatus.PROCESSING) {
                if (process.getStartTime() == null) {
                    process.setStartTime(LocalDateTime.now());
                }
                process.setEndTime(null);
            } else if (newStatus == ProcessStatus.COMPLETED) {
                LocalDateTime now = LocalDateTime.now();
                if (process.getStartTime() == null) {
                    process.setStartTime(now);
                }
                process.setEndTime(now);
            }
        }

        Process saved = processRepository.save(process);
        recalculateMoldProgress(process.getMold().getId());
        return saved;
    }

    @Transactional
    public void deleteProcess(Long id) {
        Process process = processRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));
        Long moldId = process.getMold().getId();
        processRepository.delete(process);
        recalculateMoldProgress(moldId);
    }

    @Transactional
    public Process startProcess(Long id) {
        Process process = processRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));

        if (process.getStatus() == ProcessStatus.PROCESSING) {
            throw new BusinessException("工序已在进行中");
        }
        if (process.getStatus() == ProcessStatus.COMPLETED) {
            throw new BusinessException("工序已完成");
        }

        process.setStatus(ProcessStatus.PROCESSING);
        process.setStartTime(LocalDateTime.now());
        Process saved = processRepository.save(process);
        recalculateMoldProgress(process.getMold().getId());
        return saved;
    }

    @Transactional
    public Process completeProcess(Long id) {
        Process process = processRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));

        if (process.getStatus() == ProcessStatus.COMPLETED) {
            throw new BusinessException("工序已完成");
        }
        if (process.getStatus() == ProcessStatus.PENDING) {
            throw new BusinessException("工序未开始");
        }

        process.setStatus(ProcessStatus.COMPLETED);
        process.setEndTime(LocalDateTime.now());
        Process saved = processRepository.save(process);
        recalculateMoldProgress(process.getMold().getId());
        return saved;
    }

    private void recalculateMoldProgress(Long moldId) {
        Mold mold = moldRepository.findById(moldId)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + moldId));

        List<Process> processes = processRepository.findByMoldIdOrderByCreatedAtAsc(moldId);
        int total = processes.size();
        long completedCount = processes.stream()
                .filter(p -> p.getStatus() == ProcessStatus.COMPLETED)
                .count();
        long processingCount = processes.stream()
                .filter(p -> p.getStatus() == ProcessStatus.PROCESSING)
                .count();

        int progress = total == 0 ? 0 : (int) Math.round(completedCount * 100.0 / total);
        mold.setProgress(progress);

        if (total > 0 && completedCount == total) {
            mold.setStatus(MoldStatus.COMPLETED);
            if (mold.getStartProductionTime() == null) {
                mold.setStartProductionTime(LocalDateTime.now());
            }
            if (mold.getCompletionTime() == null) {
                mold.setCompletionTime(LocalDateTime.now());
            }
        } else if (completedCount > 0 || processingCount > 0) {
            mold.setStatus(MoldStatus.PROCESSING);
            if (mold.getStartProductionTime() == null) {
                mold.setStartProductionTime(LocalDateTime.now());
            }
            mold.setCompletionTime(null);
        } else {
            mold.setStatus(MoldStatus.PENDING);
            mold.setCompletionTime(null);
        }

        moldRepository.save(mold);
    }
}
