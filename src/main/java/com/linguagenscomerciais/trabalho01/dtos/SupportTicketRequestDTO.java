package com.linguagenscomerciais.trabalho01.dtos;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.linguagenscomerciais.trabalho01.models.SupportTicket;
import com.linguagenscomerciais.trabalho01.models.enums.Priority;
import com.linguagenscomerciais.trabalho01.models.enums.Status;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SupportTicketRequestDTO(

        @NotBlank
        @JsonAlias({"titulo", "título"})
        String title,

        @NotBlank
        @JsonAlias("solicitante")
        String requester,

        @NotBlank
        @JsonAlias({"setor", "departamento"})
        String department,

        @NotNull
        @JsonAlias("prioridade")
        Priority priority,

        @JsonAlias("estado")
        Status status
) {
        public SupportTicket toEntity() {
                return new SupportTicket(
                     title,
                     requester,
                     department,
                     priority,
                     status
                );

        }
}
