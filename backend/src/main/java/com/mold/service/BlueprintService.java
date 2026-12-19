package com.mold.service;

import com.mold.dto.BlueprintRequest;
import com.mold.entity.Blueprint;
import com.mold.entity.Mold;
import com.mold.exception.ResourceNotFoundException;
import com.mold.repository.BlueprintRepository;
import com.mold.repository.MoldRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BlueprintService {

    private final BlueprintRepository blueprintRepository;
    private final MoldRepository moldRepository;

    public List<Blueprint> getBlueprintsByMoldId(Long moldId) {
        return blueprintRepository.findByMold_IdOrderByCreatedAtDesc(moldId);
    }

    public Blueprint getBlueprintById(Long id) {
        return blueprintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("图纸不存在，id: " + id));
    }

    @Transactional
    public Blueprint createBlueprint(BlueprintRequest request) {
        Mold mold = moldRepository.findById(request.getMoldId())
                .orElseThrow(() -> new ResourceNotFoundException("模具不存在，id: " + request.getMoldId()));

        Blueprint blueprint = new Blueprint();
        blueprint.setMold(mold);
        blueprint.setName(request.getName());
        blueprint.setVersion(request.getVersion());
        blueprint.setUrl(request.getUrl());
        return blueprintRepository.save(blueprint);
    }

    @Transactional
    public Blueprint updateBlueprint(Long id, BlueprintRequest request) {
        Blueprint blueprint = blueprintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("图纸不存在，id: " + id));

        blueprint.setName(request.getName());
        blueprint.setVersion(request.getVersion());
        blueprint.setUrl(request.getUrl());

        return blueprintRepository.save(blueprint);
    }

    @Transactional
    public void deleteBlueprint(Long id) {
        Blueprint blueprint = blueprintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("图纸不存在，id: " + id));
        blueprintRepository.delete(blueprint);
    }
}
