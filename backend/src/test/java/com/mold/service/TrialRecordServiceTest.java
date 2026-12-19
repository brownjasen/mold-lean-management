package com.mold.service;

import com.mold.dto.TrialRecordRequest;
import com.mold.entity.TrialRecord;
import com.mold.entity.TrialRecord.IssueStatus;
import com.mold.entity.TrialRecord.TrialResult;
import com.mold.exception.ResourceNotFoundException;
import com.mold.repository.MoldRepository;
import com.mold.repository.TrialRecordRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrialRecordServiceTest {

    @Mock
    private TrialRecordRepository trialRecordRepository;

    @Mock
    private MoldRepository moldRepository;

    @InjectMocks
    private TrialRecordService trialRecordService;

    @Test
    void createTrialRecord_setsOpenForFailAndClosedForPass() {
        when(moldRepository.existsById(1L)).thenReturn(true);
        when(trialRecordRepository.save(any(TrialRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        TrialRecordRequest failReq = new TrialRecordRequest();
        failReq.setMoldId(1L);
        failReq.setTrialRound("T0");
        failReq.setResult(TrialResult.FAIL);
        failReq.setDefectSummary("飞边超差");

        TrialRecord failRecord = trialRecordService.create(failReq);
        assertEquals(IssueStatus.OPEN, failRecord.getIssueStatus());

        TrialRecordRequest passReq = new TrialRecordRequest();
        passReq.setMoldId(1L);
        passReq.setTrialRound("T1");
        passReq.setResult(TrialResult.PASS);

        TrialRecord passRecord = trialRecordService.create(passReq);
        assertEquals(IssueStatus.CLOSED, passRecord.getIssueStatus());
    }

    @Test
    void createTrialRecord_throwsWhenMoldMissing() {
        when(moldRepository.existsById(99L)).thenReturn(false);

        TrialRecordRequest req = new TrialRecordRequest();
        req.setMoldId(99L);
        req.setTrialRound("T0");
        req.setResult(TrialResult.FAIL);

        assertThrows(ResourceNotFoundException.class, () -> trialRecordService.create(req));
    }

    @Test
    void updateIssueStatus_transitionsCorrectly() {
        TrialRecord existing = new TrialRecord();
        existing.setId(5L);
        existing.setIssueStatus(IssueStatus.OPEN);

        when(trialRecordRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(trialRecordRepository.save(any(TrialRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        TrialRecord updated = trialRecordService.updateIssueStatus(5L, IssueStatus.IN_REPAIR);
        assertEquals(IssueStatus.IN_REPAIR, updated.getIssueStatus());
    }
}
