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

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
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

    public List<Process> getAllScheduleProcesses() {
        List<Process> all = processRepository.findAll();
        all.sort(Comparator.comparing(
                p -> p.getPlannedStart() != null ? p.getPlannedStart() : p.getCreatedAt(),
                Comparator.nullsLast(Comparator.naturalOrder())
        ));
        return all;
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
        process.setMachineCode(request.getMachineCode());
        process.setPlannedHours(request.getPlannedHours());
        process.setPlannedStart(request.getPlannedStart());
        process.setPlannedEnd(request.getPlannedEnd());
        process.setExceptionNote(request.getExceptionNote());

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
        if (request.getMachineCode() != null) {
            process.setMachineCode(request.getMachineCode());
        }
        if (request.getPlannedHours() != null) {
            process.setPlannedHours(request.getPlannedHours());
        }
        if (request.getPlannedStart() != null) {
            process.setPlannedStart(request.getPlannedStart());
        }
        if (request.getPlannedEnd() != null) {
            process.setPlannedEnd(request.getPlannedEnd());
        }
        if (request.getExceptionNote() != null) {
            process.setExceptionNote(request.getExceptionNote());
        }

        if (request.getStatus() != null && request.getStatus() != process.getStatus()) {
            ProcessStatus newStatus = request.getStatus();
            process.setStatus(newStatus);
            if (newStatus == ProcessStatus.PENDING) {
                process.setStartTime(null);
                process.setPausedAt(null);
                process.setEndTime(null);
                process.setAccumulatedMinutes(0L);
                process.setActualHours(0.0);
            } else if (newStatus == ProcessStatus.PROCESSING) {
                if (process.getStartTime() == null) {
                    process.setStartTime(LocalDateTime.now());
                }
                process.setPausedAt(null);
                process.setEndTime(null);
            } else if (newStatus == ProcessStatus.PAUSED) {
                process.setPausedAt(LocalDateTime.now());
            } else if (newStatus == ProcessStatus.COMPLETED) {
                LocalDateTime now = LocalDateTime.now();
                if (process.getStartTime() == null) {
                    process.setStartTime(now);
                }
                process.setPausedAt(null);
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
        process.setPausedAt(null);
        process.setExceptionNote(null);
        Process saved = processRepository.save(process);
        recalculateMoldProgress(process.getMold().getId());
        return saved;
    }

    @Transactional
    public Process pauseProcess(Long id, String reason) {
        Process process = processRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));

        if (process.getStatus() != ProcessStatus.PROCESSING) {
            throw new BusinessException("仅进行中的工序可暂停");
        }

        LocalDateTime now = LocalDateTime.now();
        long accrued = accumulateElapsedMinutes(process, now);
        process.setAccumulatedMinutes(accrued);
        process.setActualHours(roundTwoDecimals(accrued / 60.0));
        process.setPausedAt(now);
        process.setExceptionNote(reason != null && !reason.isBlank() ? reason.trim() : "暂停待料/异常");
        process.setStatus(ProcessStatus.PAUSED);

        Process saved = processRepository.save(process);
        recalculateMoldProgress(process.getMold().getId());
        return saved;
    }

    @Transactional
    public Process resumeProcess(Long id) {
        Process process = processRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));

        if (process.getStatus() != ProcessStatus.PAUSED) {
            throw new BusinessException("仅暂停中的工序可恢复");
        }

        process.setStatus(ProcessStatus.PROCESSING);
        process.setStartTime(LocalDateTime.now());
        process.setPausedAt(null);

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

        LocalDateTime now = LocalDateTime.now();
        long accrued = process.getAccumulatedMinutes() != null ? process.getAccumulatedMinutes() : 0L;
        if (process.getStatus() == ProcessStatus.PROCESSING) {
            accrued = accumulateElapsedMinutes(process, now);
        }
        process.setAccumulatedMinutes(accrued);
        process.setActualHours(roundTwoDecimals(accrued / 60.0));
        process.setStatus(ProcessStatus.COMPLETED);
        process.setPausedAt(null);
        process.setEndTime(now);

        Process saved = processRepository.save(process);
        recalculateMoldProgress(process.getMold().getId());
        return saved;
    }

    private long accumulateElapsedMinutes(Process process, LocalDateTime now) {
        long base = process.getAccumulatedMinutes() != null ? process.getAccumulatedMinutes() : 0L;
        if (process.getStartTime() == null) {
            return base;
        }
        long diff = Math.max(0L, Duration.between(process.getStartTime(), now).toMinutes());
        return base + diff;
    }

    private double roundTwoDecimals(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    private void recalculateMoldProgress(Long moldId) {
        Mold mold = moldRepository.findById(moldId)
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + moldId));

        List<Process> processes = processRepository.findByMoldIdOrderByCreatedAtAsc(moldId);
        int total = processes.size();
        long completedCount = processes.stream()
                .filter(p -> p.getStatus() == ProcessStatus.COMPLETED)
                .count();
        long activeCount = processes.stream()
                .filter(p -> p.getStatus() == ProcessStatus.PROCESSING || p.getStatus() == ProcessStatus.PAUSED)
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
        } else if (completedCount > 0 || activeCount > 0) {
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
