package com.linguagenscomerciais.trabalho01.dtos;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.linguagenscomerciais.trabalho01.models.SupportTicket;
import com.linguagenscomerciais.trabalho01.models.enums.Priority;
import com.linguagenscomerciais.trabalho01.models.enums.Status;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SupportTicketRequestDTO(

        @NotBlank (message = "O Título não pode estar em branco!")
        @JsonAlias({"titulo", "título"})
        String title,

        @NotBlank (message = "O solicitante não pode ser vazio!")
        @JsonAlias("solicitante")
        String requester,

        @NotBlank (message = "O departamento não pode estar em branco!")
        @JsonAlias({"setor", "departamento"})
        String department,

        @NotNull (message = "A prioridade não pode ser nula!")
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
