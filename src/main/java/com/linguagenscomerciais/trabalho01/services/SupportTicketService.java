package com.linguagenscomerciais.trabalho01.services;

import com.linguagenscomerciais.trabalho01.dtos.SupportTicketRequestDTO;
import com.linguagenscomerciais.trabalho01.dtos.SupportTicketResponseDTO;
import com.linguagenscomerciais.trabalho01.models.SupportTicket;
import com.linguagenscomerciais.trabalho01.models.enums.Priority;
import com.linguagenscomerciais.trabalho01.models.enums.Status;
import com.linguagenscomerciais.trabalho01.repositories.SupportTicketRepository;
import com.linguagenscomerciais.trabalho01.services.exceptions.ResourceNotFoundException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class SupportTicketService {

    private final SupportTicketRepository repository;

    @Transactional(readOnly = true)
    public List<SupportTicketResponseDTO> findAll() {
        List<SupportTicket> supportTickets = repository.findAll();

        return supportTickets.stream().map(SupportTicketResponseDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public SupportTicketResponseDTO findById(Long id) {
        Optional<SupportTicket> supportTicket = repository.findById(id);

        return SupportTicketResponseDTO.fromEntity(supportTicket.orElseThrow(() -> new ResourceNotFoundException(id)));
    }

    @Transactional
    public SupportTicketResponseDTO insert(SupportTicketRequestDTO request) {
        SupportTicket supportTicket = request.toEntity();

        if (supportTicket.getStatus() == null) {
            supportTicket.setStatus(Status.ABERTO);
        }

        supportTicket = repository.save(supportTicket);

        return SupportTicketResponseDTO.fromEntity(supportTicket);
    }

    @Transactional(readOnly = true)
    public List<SupportTicketResponseDTO> findByDepartment(String department) {
        List<SupportTicket> supportTickets = repository.findByDepartmentIgnoreCase(department);

        return supportTickets.stream().map(SupportTicketResponseDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public List<SupportTicketResponseDTO> findByPriority(String level) {
        try {
            Priority priority = Priority.valueOf(level.toUpperCase());
            List<SupportTicket> supportTickets = repository.findByPriority(priority);

            return supportTickets.stream().map(SupportTicketResponseDTO::fromEntity).toList();

        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Prioridade inválida: " + level);
        }

    }

    @Transactional(readOnly = true)
    public List<SupportTicketResponseDTO> findByTitle(String title) {
        List<SupportTicket> supportTickets = repository.findByTitleContainingIgnoreCase(title);

        return supportTickets.stream().map(SupportTicketResponseDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public List<SupportTicketResponseDTO> findCriticalTickets() {
        List<SupportTicket> supportTickets = repository.findByPriorityAndStatusNot(Priority.ALTA, Status.RESOLVIDO);

        return supportTickets.stream().map(SupportTicketResponseDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getTicketsSummary() {
        Map<String, Long> summary = new LinkedHashMap<>();
        long opened = repository.countByStatus(Status.ABERTO);
        long solving = repository.countByStatus(Status.EM_ANDAMENTO);
        long solved = repository.countByStatus(Status.RESOLVIDO);
        long total = repository.count();

        summary.put("abertos", opened);
        summary.put("emAndamento", solving);
        summary.put("resolvidos", solved);
        summary.put("total", total);

        return summary;
    }

    @Transactional
    public SupportTicketResponseDTO update(Long id, SupportTicketRequestDTO request) {
        try {
            SupportTicket entity = repository.getReferenceById(id);
            updateData(entity, request);
            SupportTicket supportTicket = repository.save(entity);
            return SupportTicketResponseDTO.fromEntity(supportTicket);
        } catch (EntityNotFoundException e) {
            throw new ResourceNotFoundException(id);
        }
    }

    private void updateData(SupportTicket entity, SupportTicketRequestDTO request) {
        entity.setTitle(request.title());
        entity.setRequester(request.requester());
        entity.setDepartment(request.department());
        entity.setPriority(request.priority());
        entity.setStatus(request.status());
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException(id);
        }
        repository.deleteById(id);
    }
}
