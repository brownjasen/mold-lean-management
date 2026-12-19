package com.mold.service;

import com.mold.dto.TrialRecordRequest;
import com.mold.entity.TrialRecord;
import com.mold.entity.TrialRecord.IssueStatus;
import com.mold.entity.TrialRecord.TrialResult;
import com.mold.exception.ResourceNotFoundException;
import com.mold.repository.MoldRepository;
import com.mold.repository.TrialRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TrialRecordService {

    private final TrialRecordRepository trialRecordRepository;
    private final MoldRepository moldRepository;

    public List<TrialRecord> getByMoldId(Long moldId) {
        return trialRecordRepository.findByMoldIdOrderByTrialDateDescCreatedAtDesc(moldId);
    }

    @Transactional
    public TrialRecord create(TrialRecordRequest request) {
        if (!moldRepository.existsById(request.getMoldId())) {
            throw new ResourceNotFoundException("模具不存在，id: " + request.getMoldId());
        }

        TrialRecord record = new TrialRecord();
        record.setMoldId(request.getMoldId());
        record.setTrialRound(request.getTrialRound().trim());
        record.setTrialDate(request.getTrialDate() != null ? request.getTrialDate() : LocalDateTime.now());
        record.setMachineCode(request.getMachineCode());
        record.setResult(request.getResult());
        record.setDefectSummary(request.getDefectSummary());
        record.setRootCause(request.getRootCause());
        record.setCorrectiveAction(request.getCorrectiveAction());
        record.setOwner(request.getOwner());
        record.setPhotoUrl(request.getPhotoUrl());

        if (request.getIssueStatus() != null) {
            record.setIssueStatus(request.getIssueStatus());
        } else {
            record.setIssueStatus(request.getResult() == TrialResult.PASS ? IssueStatus.CLOSED : IssueStatus.OPEN);
        }

        return trialRecordRepository.save(record);
    }

    @Transactional
    public TrialRecord update(Long id, TrialRecordRequest request) {
        TrialRecord record = trialRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("试模记录不存在，id: " + id));

        record.setTrialRound(request.getTrialRound().trim());
        if (request.getTrialDate() != null) {
            record.setTrialDate(request.getTrialDate());
        }
        record.setMachineCode(request.getMachineCode());
        record.setResult(request.getResult());
        record.setDefectSummary(request.getDefectSummary());
        record.setRootCause(request.getRootCause());
        record.setCorrectiveAction(request.getCorrectiveAction());
        record.setOwner(request.getOwner());
        if (request.getIssueStatus() != null) {
            record.setIssueStatus(request.getIssueStatus());
        }
        if (request.getPhotoUrl() != null) {
            record.setPhotoUrl(request.getPhotoUrl());
        }

        return trialRecordRepository.save(record);
    }

    @Transactional
    public TrialRecord updateIssueStatus(Long id, IssueStatus status) {
        TrialRecord record = trialRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("试模记录不存在，id: " + id));
        record.setIssueStatus(status);
        return trialRecordRepository.save(record);
    }

    @Transactional
    public void delete(Long id) {
        TrialRecord record = trialRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("试模记录不存在，id: " + id));
        trialRecordRepository.delete(record);
    }
}
