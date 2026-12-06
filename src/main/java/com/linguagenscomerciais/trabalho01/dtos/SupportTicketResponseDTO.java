package com.linguagenscomerciais.trabalho01.dtos;

import com.linguagenscomerciais.trabalho01.models.SupportTicket;
import com.linguagenscomerciais.trabalho01.models.enums.Priority;
import com.linguagenscomerciais.trabalho01.models.enums.Status;

public record SupportTicketResponseDTO(
        Long id,
        String title,
        String requester,
        String department,
        Priority priority,
        Status status
) {
    public static SupportTicketResponseDTO fromEntity(SupportTicket ticket) {
        return new SupportTicketResponseDTO(
                ticket.getId(),
                ticket.getTitle(),
                ticket.getRequester(),
                ticket.getDepartment(),
                ticket.getPriority(),
                ticket.getStatus()
        );
    }
}
