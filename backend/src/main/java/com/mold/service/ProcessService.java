package com.mold.service;

import com.mold.dto.ProcessRequest;
import com.mold.dto.SchedulePlan;
import com.mold.dto.SchedulePlan.Change;
import com.mold.entity.Mold;
import com.mold.entity.Mold.MoldStatus;
import com.mold.entity.Process;
import com.mold.entity.Process.ModuleType;
import com.mold.entity.Process.ProcessStatus;
import com.mold.exception.BusinessException;
import com.mold.exception.ResourceNotFoundException;
import com.mold.exception.ScheduleConflictException;
import com.mold.repository.MoldRepository;
import com.mold.repository.ProcessRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ProcessService {

    private final ProcessRepository processRepository;
    private final MoldRepository moldRepository;

    public List<Process> getProcessesByMoldId(Long moldId) {
        return processRepository.findByMold_IdOrderByCreatedAtAsc(moldId);
    }

    public List<Process> getProcessesByMoldIdAndModule(Long moldId, ModuleType moduleType) {
        return processRepository.findByMold_IdAndModuleType(moldId, moduleType);
    }

    public List<Process> getAllScheduleProcesses() {
        List<Process> all = processRepository.findAll();
        all.sort(Comparator.comparing(
                p -> p.getPlannedStart() != null ? p.getPlannedStart() : p.getCreatedAt(),
                Comparator.nullsLast(Comparator.naturalOrder())
        ));
        return all;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void applySchedule(SchedulePlan plan) {
        Map<Long, Change> changes = new HashMap<>();
        for (Change change : plan.changes()) {
            if (changes.put(change.id(), change) != null) {
                throw new BusinessException("排程中存在重复工序");
            }
        }

        // 按固定顺序获取模具和机台锁，再校验预览时的排程及当前在制任务。
        List<Long> moldIds = plan.changes().stream().map(Change::moldId).distinct().sorted().toList();
        for (Long moldId : moldIds) {
            moldRepository.findForUpdate(moldId).orElseThrow(ProcessService::stalePlan);
        }
        List<String> machines = plan.changes().stream().map(Change::machineCode).distinct().sorted().toList();
        machines.forEach(processRepository::lockMachine);
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        for (Process running : processRepository.findActiveOnMachines(machines)) {
            LocalDateTime available = availableAfter(running, now);
            String machine = Schedule.of(running).machine();
            if (plan.changes().stream().anyMatch(c -> c.machineCode().equals(machine) && c.start().isBefore(available))) {
                throw stalePlan();
            }
        }

        List<Process> pending = new ArrayList<>();
        for (Long moldId : moldIds) {
            List<Process> tasks = processRepository.findByMold_IdOrderByCreatedAtAsc(moldId);
            LocalDateTime earliest = now;
            for (Process task : tasks) {
                if (task.getStatus() == ProcessStatus.PROCESSING || task.getStatus() == ProcessStatus.PAUSED) {
                    LocalDateTime available = availableAfter(task, now);
                    if (available.isAfter(earliest)) {
                        earliest = available;
                    }
                }
            }
            for (Process task : tasks) {
                if (task.getStatus() != ProcessStatus.PENDING) {
                    continue;
                }
                Change change = changes.remove(task.getId());
                verifyChange(task, change, earliest);
                earliest = change.end();
                pending.add(task);
                task.setPlannedStart(change.start());
                task.setPlannedEnd(change.end());
            }
        }
        if (!changes.isEmpty()) {
            throw stalePlan();
        }
        // 同一批工序可交换时段。针对最终时间窗检查冲突，任何失败均回滚整批。
        processRepository.flush();
        pending.forEach(task -> checkConflicts(task, Schedule.of(task)));
    }

    private static ScheduleConflictException stalePlan() {
        return new ScheduleConflictException("工序、交期或机台状态已变化，或排产起点已过，请刷新预览");
    }

    private static LocalDateTime availableAfter(Process task, LocalDateTime now) {
        Schedule schedule = Schedule.of(task);
        if (schedule.completed() || task.getStatus() == ProcessStatus.PAUSED
                || schedule.start() == null || !schedule.finish().isAfter(now)) {
            throw stalePlan();
        }
        return schedule.finish();
    }

    private static void verifyChange(Process task, Change change, LocalDateTime earliest) {
        Schedule schedule = Schedule.of(task);
        Mold mold = task.getMold();
        if (change == null || !mold.getId().equals(change.moldId()) || mold.getStatus() == MoldStatus.COMPLETED
                || !schedule.machine().equals(change.machineCode())
                || !Objects.equals(schedule.hours(), change.plannedHours())
                || !Objects.equals(schedule.start(), change.previousStart())
                || !Objects.equals(schedule.end(), change.previousEnd())
                || !Objects.equals(mold.getDueDate(), change.dueDate())
                || !Objects.equals(mold.getPriority(), change.priority())
                || change.start().isBefore(earliest)) {
            throw stalePlan();
        }
        double hours = schedule.hours() == null ? 8 : schedule.hours();
        long seconds = Math.round(hours * 3600);
        if (seconds <= 0 || !change.start().plusSeconds(seconds).equals(change.end())) {
            throw new BusinessException("排程时段与计划工时不一致");
        }
    }

    public Process getProcessById(Long id) {
        return processRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Process createProcess(ProcessRequest request) {
        // 与编辑工序保持一致，先锁模具，再锁机台。
        Mold mold = moldRepository.findForUpdate(request.getMoldId())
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

        validateSchedule(process, null);
        Process saved = processRepository.save(process);
        recalculateMoldProgress(mold.getId());
        return saved;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Process updateProcess(Long id, ProcessRequest request) {
        Process process = processRepository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));

        Schedule previous = Schedule.of(process);
        process.setName(request.getName());
        process.setModuleType(request.getModuleType());
        process.setOperator(request.getOperator());
        if (request.getMachineCode() != null) {
            process.setMachineCode(request.getMachineCode());
        }
        if (request.getPlannedHours() != null) {
            process.setPlannedHours(request.getPlannedHours());
        }
        if (request.isPlannedStartProvided()) {
            process.setPlannedStart(request.getPlannedStart());
        }
        if (request.isPlannedEndProvided()) {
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

        validateSchedule(process, previous);
        Process saved = processRepository.save(process);
        recalculateMoldProgress(process.getMold().getId());
        return saved;
    }

    private record Schedule(String machine, LocalDateTime start, LocalDateTime end,
                            Double hours, boolean completed) {
        static Schedule of(Process process) {
            String code = process.getMachineCode();
            return new Schedule(code == null ? "" : code.trim().toUpperCase(Locale.ROOT),
                    process.getPlannedStart(), process.getPlannedEnd(), process.getPlannedHours(),
                    process.getStatus() == ProcessStatus.COMPLETED);
        }

        LocalDateTime finish() {
            if (end != null) {
                return end;
            }
            double duration = hours != null && hours > 0 ? hours : 8;
            return start.plusSeconds(Math.round(duration * 3600));
        }
    }

    private void validateSchedule(Process process, Schedule previous) {
        Schedule schedule = Schedule.of(process);
        if (schedule.equals(previous)) {
            return;
        }
        if (schedule.hours() != null && (!Double.isFinite(schedule.hours()) || schedule.hours() <= 0)) {
            throw new BusinessException("计划工时必须大于 0");
        }
        if (schedule.start() == null && schedule.end() != null) {
            throw new BusinessException("请填写计划开始时间");
        }
        if (schedule.start() != null && !schedule.finish().isAfter(schedule.start())) {
            throw new BusinessException("计划完成时间必须晚于计划开始时间");
        }
        process.setMachineCode(schedule.machine());
        if (schedule.completed() || schedule.machine().isEmpty() || schedule.start() == null) {
            return;
        }

        processRepository.lockMachine(schedule.machine());
        checkConflicts(process, schedule);
    }

    private void checkConflicts(Process process, Schedule schedule) {
        List<Process> candidates = processRepository.findPotentialConflicts(
                schedule.machine(), schedule.start(), schedule.finish());
        for (Process other : candidates) {
            if (other.getId().equals(process.getId())) {
                continue;
            }
            Schedule occupied = Schedule.of(other);
            if (occupied.finish().isAfter(schedule.start())) {
                DateTimeFormatter format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                throw new ScheduleConflictException("机台 " + schedule.machine() + " 排程冲突："
                        + other.getMoldCode() + "「" + other.getName() + "」已占用 "
                        + occupied.start().format(format) + " 至 " + occupied.finish().format(format));
            }
        }
    }

    @Transactional
    public void deleteProcess(Long id) {
        Process process = processRepository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("工序不存在，id: " + id));
        Long moldId = process.getMold().getId();
        processRepository.delete(process);
        recalculateMoldProgress(moldId);
    }

    @Transactional
    public Process startProcess(Long id) {
        Process process = processRepository.findForUpdate(id)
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
        Process process = processRepository.findForUpdate(id)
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
        Process process = processRepository.findForUpdate(id)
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
        Process process = processRepository.findForUpdate(id)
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

        List<Process> processes = processRepository.findByMold_IdOrderByCreatedAtAsc(moldId);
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
