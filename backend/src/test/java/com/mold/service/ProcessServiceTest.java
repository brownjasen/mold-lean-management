package com.mold.service;

import com.mold.dto.ProcessRequest;
import com.mold.entity.Mold;
import com.mold.entity.Mold.MoldStatus;
import com.mold.entity.Process;
import com.mold.entity.Process.ModuleType;
import com.mold.entity.Process.ProcessStatus;
import com.mold.exception.ResourceNotFoundException;
import com.mold.repository.MoldRepository;
import com.mold.repository.ProcessRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

        Process savedProcess = new Process();
        savedProcess.setId(10L);
        savedProcess.setMold(mold);
        savedProcess.setName("粗加工");
        savedProcess.setModuleType(ModuleType.FRAME);
        savedProcess.setStatus(ProcessStatus.PENDING);

        when(moldRepository.findById(1L)).thenReturn(Optional.of(mold));
        when(processRepository.save(any(Process.class))).thenReturn(savedProcess);
        when(processRepository.findByMoldIdOrderByCreatedAtAsc(1L)).thenReturn(List.of(savedProcess));

        Process result = processService.createProcess(request);

        assertNotNull(result);
        assertEquals(1L, result.getMoldId());
        assertEquals(0, mold.getProgress());
        assertEquals(MoldStatus.PENDING, mold.getStatus());
        verify(moldRepository).save(mold);
    }

    @Test
    void createProcess_throwsNotFoundWhenMoldMissing() {
        ProcessRequest request = new ProcessRequest();
        request.setMoldId(999L);
        request.setName("下料");
        request.setModuleType(ModuleType.FRAME);

        when(moldRepository.findById(999L)).thenReturn(Optional.empty());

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

        when(processRepository.findById(1L)).thenReturn(Optional.of(p1));
        when(processRepository.findById(2L)).thenReturn(Optional.of(p2));
        when(processRepository.save(any(Process.class))).thenAnswer(inv -> inv.getArgument(0));
        when(moldRepository.findById(1L)).thenReturn(Optional.of(mold));
        when(processRepository.findByMoldIdOrderByCreatedAtAsc(1L)).thenReturn(List.of(p1, p2));

        // 1. Start p1 -> mold becomes PROCESSING, progress 0
        processService.startProcess(1L);
        assertEquals(ProcessStatus.PROCESSING, p1.getStatus());
        assertEquals(MoldStatus.PROCESSING, mold.getStatus());
        assertNotNull(mold.getStartProductionTime());

        // 2. Complete p1 -> 1/2 = 50%, still PROCESSING
        processService.completeProcess(1L);
        assertEquals(ProcessStatus.COMPLETED, p1.getStatus());
        assertEquals(50, mold.getProgress());
        assertEquals(MoldStatus.PROCESSING, mold.getStatus());

        // 3. Start and complete p2 -> 2/2 = 100%, COMPLETED
        processService.startProcess(2L);
        processService.completeProcess(2L);
        assertEquals(100, mold.getProgress());
        assertEquals(MoldStatus.COMPLETED, mold.getStatus());
        assertNotNull(mold.getCompletionTime());
    }
}
