package com.linguagenscomerciais.trabalho01.controllers;

import com.linguagenscomerciais.trabalho01.dtos.SupportTicketRequestDTO;
import com.linguagenscomerciais.trabalho01.dtos.SupportTicketResponseDTO;
import com.linguagenscomerciais.trabalho01.services.SupportTicketService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(value = "/chamados")
@RequiredArgsConstructor
public class SupportTicketController {

    private final SupportTicketService supportTicketService;

    @GetMapping
    public ResponseEntity<List<SupportTicketResponseDTO>> findAll() {
        List<SupportTicketResponseDTO> tickets = supportTicketService.findAll();
        return ResponseEntity.ok().body(tickets);
    }

    @GetMapping(value = "/{id}")
    public ResponseEntity<SupportTicketResponseDTO> findById(@PathVariable Long id) {
        SupportTicketResponseDTO ticket = supportTicketService.findById(id);
        return ResponseEntity.ok().body(ticket);

    }

    @PostMapping
    public ResponseEntity<SupportTicketResponseDTO> insert(@Valid @RequestBody SupportTicketRequestDTO request) {
        SupportTicketResponseDTO supportTicket = supportTicketService.insert(request);
        URI uri = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(supportTicket.id()).toUri();
        return ResponseEntity.created(uri).body(supportTicket);
    }

    @GetMapping(value = "/setor")
    public ResponseEntity<List<SupportTicketResponseDTO>> findByDepartment(@RequestParam("nome") String department) {
        List<SupportTicketResponseDTO> departmentTickets = supportTicketService.findByDepartment(department);
        return ResponseEntity.ok().body(departmentTickets);
    }

    @GetMapping(value = "/prioridade")
    public ResponseEntity<List<SupportTicketResponseDTO>> findByPriority(@RequestParam("nivel") String level) {
        List<SupportTicketResponseDTO> priorityTickets = supportTicketService.findByPriority(level);
        return ResponseEntity.ok().body(priorityTickets);
    }

    @GetMapping(value = "/busca")
    public ResponseEntity<List<SupportTicketResponseDTO>> findByTitle(@RequestParam("texto") String title) {
        List<SupportTicketResponseDTO> ticketTitles = supportTicketService.findByTitle(title);
        return ResponseEntity.ok().body(ticketTitles);
    }

    @GetMapping(value = "/criticos")
    public ResponseEntity<List<SupportTicketResponseDTO>> findCriticalTickets() {
        List<SupportTicketResponseDTO> criticalTickets = supportTicketService.findCriticalTickets();
        return ResponseEntity.ok().body(criticalTickets);
    }

    @GetMapping(value = "/resumo")
    public ResponseEntity<Map<String, Long>> getTicketsSummary() {
        Map<String, Long> summary = supportTicketService.getTicketsSummary();
        return ResponseEntity.ok().body(summary);
    }

    @PutMapping(value = "/{id}")
    public ResponseEntity<SupportTicketResponseDTO> update(@PathVariable Long id, @Valid @RequestBody SupportTicketRequestDTO request) {
        SupportTicketResponseDTO supportTicket = supportTicketService.update(id, request);
        return ResponseEntity.ok().body(supportTicket);
    }

    @DeleteMapping(value = "/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        supportTicketService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
