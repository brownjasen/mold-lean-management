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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProcessServiceTest {

    @Mock
    private ProcessRepository processRepository;

    @Mock
    private MoldRepository moldRepository;

    @InjectMocks
    private ProcessService processService;

    private Mold mold;

    @BeforeEach
    void setUp() {
        mold = new Mold();
        mold.setId(1L);
        mold.setMoldCode("MD-2026-001");
        mold.setStatus(MoldStatus.PENDING);
        mold.setProgress(0);
    }

    @Test
    void createProcess_bindsMoldAndRecalculatesProgress() {
        ProcessRequest request = new ProcessRequest();
        request.setMoldId(1L);
        request.setName("粗加工");
        request.setModuleType(ModuleType.FRAME);
        request.setOperator("张三");
        request.setMachineCode("CNC-01");
        request.setPlannedHours(12.0);

        Process savedProcess = new Process();
        savedProcess.setId(10L);
        savedProcess.setMold(mold);
        savedProcess.setName("粗加工");
        savedProcess.setModuleType(ModuleType.FRAME);
        savedProcess.setMachineCode("CNC-01");
        savedProcess.setPlannedHours(12.0);
        savedProcess.setStatus(ProcessStatus.PENDING);

        when(moldRepository.findForUpdate(1L)).thenReturn(Optional.of(mold));
        when(moldRepository.findById(1L)).thenReturn(Optional.of(mold));
        when(processRepository.save(any(Process.class))).thenReturn(savedProcess);
        when(processRepository.findByMold_IdOrderByCreatedAtAsc(1L)).thenReturn(List.of(savedProcess));

        Process result = processService.createProcess(request);

        assertNotNull(result);
        assertEquals(1L, result.getMoldId());
        assertEquals("CNC-01", result.getMachineCode());
        assertEquals(0, mold.getProgress());
        assertEquals(MoldStatus.PENDING, mold.getStatus());
        verify(moldRepository).save(mold);
    }

    private ProcessRequest scheduledRequest(LocalDateTime start) {
        ProcessRequest request = new ProcessRequest();
        request.setMoldId(1L);
        request.setName("精加工");
        request.setModuleType(ModuleType.FRAME);
        request.setMachineCode(" cnc-01 ");
        request.setPlannedStart(start);
        request.setPlannedHours(2.5);
        return request;
    }

    @Test
    void createRejectsOverlapWithPausedProcessFromAnotherMold() {
        LocalDateTime start = LocalDateTime.of(2026, 5, 1, 8, 0);
        Process other = new Process();
        other.setId(7L);
        Mold otherMold = new Mold();
        otherMold.setMoldCode("MD-002");
        other.setMold(otherMold);
        other.setStatus(ProcessStatus.PAUSED);
        other.setMachineCode("CNC-01");
        other.setName("粗铣");
        other.setPlannedStart(start.minusHours(1));
        other.setPlannedHours(1.5);
        when(moldRepository.findForUpdate(1L)).thenReturn(Optional.of(mold));
        when(processRepository.findPotentialConflicts("CNC-01", start, start.plusMinutes(150)))
                .thenReturn(List.of(other));

        ScheduleConflictException error = assertThrows(ScheduleConflictException.class,
                () -> processService.createProcess(scheduledRequest(start)));

        assertTrue(error.getMessage().contains("MD-002「粗铣」"));
        assertTrue(error.getMessage().contains("08:30:00"));
        verify(processRepository).lockMachine("CNC-01");
        verify(processRepository, never()).save(any());
    }

    @Test
    void editIgnoresItselfAndAllowsAdjacentBookingsWithInferredFinish() {
        LocalDateTime start = LocalDateTime.of(2026, 5, 1, 8, 0);
        Process current = new Process();
        current.setId(4L);
        current.setMold(mold);
        Process earlier = new Process();
        earlier.setId(3L);
        earlier.setPlannedStart(start.minusHours(8));
        when(processRepository.findForUpdate(4L)).thenReturn(Optional.of(current));
        when(processRepository.findPotentialConflicts("CNC-01", start, start.plusMinutes(150)))
                .thenReturn(List.of(earlier, current));
        when(processRepository.save(current)).thenReturn(current);
        when(moldRepository.findById(1L)).thenReturn(Optional.of(mold));

        Process saved = processService.updateProcess(4L, scheduledRequest(start));

        assertEquals("CNC-01", saved.getMachineCode());
        assertEquals(start, saved.getPlannedStart());
    }

    @Test
    void rejectsInvalidScheduleBeforeSaving() {
        LocalDateTime start = LocalDateTime.of(2026, 5, 1, 8, 0);
        when(moldRepository.findForUpdate(1L)).thenReturn(Optional.of(mold));
        ProcessRequest request = scheduledRequest(start);
        request.setPlannedEnd(start);
        assertThrows(BusinessException.class, () -> processService.createProcess(request));
        request.setPlannedStart(null);
        assertThrows(BusinessException.class, () -> processService.createProcess(request));
        request.setPlannedEnd(null);
        request.setPlannedHours(-1.0);
        assertThrows(BusinessException.class, () -> processService.createProcess(request));
        verifyNoInteractions(processRepository);
    }

    @Test
    void applyScheduleChecksOriginalWindowAndPreservesProcessDetails() {
        LocalDateTime start = LocalDateTime.of(2099, 1, 1, 8, 0);
        Process task = new Process();
        task.setId(7L);
        task.setMold(mold);
        task.setName("粗加工");
        task.setMachineCode("CNC-01");
        task.setPlannedHours(2.5);
        Change change = new Change(7L, 1L, "CNC-01", 2.5, null, null, null,
                mold.getPriority(), start, start.plusMinutes(150));
        SchedulePlan plan = new SchedulePlan(List.of(change));
        when(moldRepository.findForUpdate(1L)).thenReturn(Optional.of(mold));
        when(processRepository.findByMold_IdOrderByCreatedAtAsc(1L)).thenReturn(List.of(task));

        processService.applySchedule(plan);

        assertEquals(start, task.getPlannedStart());
        assertEquals(start.plusMinutes(150), task.getPlannedEnd());
        assertEquals(ProcessStatus.PENDING, task.getStatus());
        assertEquals("粗加工", task.getName());
        verify(processRepository).findPotentialConflicts("CNC-01", start, start.plusMinutes(150));
        assertThrows(ScheduleConflictException.class, () -> processService.applySchedule(plan));
    }

    @Test
    void applyScheduleRejectsPausedMachine() {
        LocalDateTime start = LocalDateTime.of(2099, 1, 1, 8, 0);
        Process paused = new Process();
        paused.setMachineCode("CNC-01");
        paused.setStatus(ProcessStatus.PAUSED);
        when(moldRepository.findForUpdate(1L)).thenReturn(Optional.of(mold));
        when(processRepository.findActiveOnMachines(List.of("CNC-01"))).thenReturn(List.of(paused));
        Change change = new Change(7L, 1L, "CNC-01", 2.0, null, null, null,
                mold.getPriority(), start, start.plusHours(2));

        assertThrows(ScheduleConflictException.class,
                () -> processService.applySchedule(new SchedulePlan(List.of(change))));
        verify(processRepository, never()).flush();
    }

    @Test
    void createProcess_throwsNotFoundWhenMoldMissing() {
        ProcessRequest request = new ProcessRequest();
        request.setMoldId(999L);
        request.setName("下料");
        request.setModuleType(ModuleType.FRAME);

        when(moldRepository.findForUpdate(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> processService.createProcess(request));
        verify(processRepository, never()).save(any());
    }

    @Test
    void startAndCompleteProcess_recalculatesParentMoldProgressAndStatus() {
        Process p1 = new Process();
        p1.setId(1L);
        p1.setMold(mold);
        p1.setName("下料");
        p1.setModuleType(ModuleType.FRAME);
        p1.setStatus(ProcessStatus.PENDING);

        Process p2 = new Process();
        p2.setId(2L);
        p2.setMold(mold);
        p2.setName("试模");
        p2.setModuleType(ModuleType.TESTING);
        p2.setStatus(ProcessStatus.PENDING);

        when(processRepository.findForUpdate(1L)).thenReturn(Optional.of(p1));
        when(processRepository.findForUpdate(2L)).thenReturn(Optional.of(p2));
        when(processRepository.save(any(Process.class))).thenAnswer(inv -> inv.getArgument(0));
        when(moldRepository.findById(1L)).thenReturn(Optional.of(mold));
        when(processRepository.findByMold_IdOrderByCreatedAtAsc(1L)).thenReturn(List.of(p1, p2));

        processService.startProcess(1L);
        assertEquals(ProcessStatus.PROCESSING, p1.getStatus());
        assertEquals(MoldStatus.PROCESSING, mold.getStatus());

        processService.completeProcess(1L);
        assertEquals(ProcessStatus.COMPLETED, p1.getStatus());
        assertEquals(50, mold.getProgress());
        assertEquals(MoldStatus.PROCESSING, mold.getStatus());

        processService.startProcess(2L);
        processService.completeProcess(2L);
        assertEquals(100, mold.getProgress());
        assertEquals(MoldStatus.COMPLETED, mold.getStatus());
    }

    @Test
    void pauseAndResumeProcess_accumulatesActualHoursAndKeepsMoldActive() {
        Process p1 = new Process();
        p1.setId(1L);
        p1.setMold(mold);
        p1.setName("电火花");
        p1.setModuleType(ModuleType.MAIN_PARTS);
        p1.setStatus(ProcessStatus.PROCESSING);
        p1.setStartTime(LocalDateTime.now().minusMinutes(90));
        p1.setAccumulatedMinutes(0L);

        when(processRepository.findForUpdate(1L)).thenReturn(Optional.of(p1));
        when(processRepository.save(any(Process.class))).thenAnswer(inv -> inv.getArgument(0));
        when(moldRepository.findById(1L)).thenReturn(Optional.of(mold));
        when(processRepository.findByMold_IdOrderByCreatedAtAsc(1L)).thenReturn(List.of(p1));

        Process paused = processService.pauseProcess(1L, "缺料等待");
        assertEquals(ProcessStatus.PAUSED, paused.getStatus());
        assertEquals("缺料等待", paused.getExceptionNote());
        assertTrue(paused.getActualHours() >= 1.4);
        assertEquals(MoldStatus.PROCESSING, mold.getStatus());

        Process resumed = processService.resumeProcess(1L);
        assertEquals(ProcessStatus.PROCESSING, resumed.getStatus());
        assertNull(resumed.getPausedAt());
    }
}
