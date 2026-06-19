package com.client.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Tabela de auditoria.
 * Guarda um histórico irreversível (append-only) de tudo o que chega da API do ECN4.
 */
@Entity
@Table(name = "ecn4_audit_log")
public class Ecn4AuditLog extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @CreationTimestamp
    @Column(name = "received_at", nullable = false, updatable = false)
    public LocalDateTime receivedAt;

    @Column(name = "equipment_code", length = 50, updatable = false)
    public String equipmentCode;

    @Column(name = "category", updatable = false)
    public Integer category;

    @Column(name = "processing_status", nullable = false, length = 50, updatable = false)
    public String processingStatus;

    @Column(name = "raw_payload", columnDefinition = "TEXT", updatable = false)
    public String rawPayload;

    @Column(name = "system_message", columnDefinition = "TEXT", updatable = false)
    public String systemMessage;

    public Ecn4AuditLog() {}

    public Ecn4AuditLog(String equipmentCode, Integer category, String processingStatus, String rawPayload) {
        if (processingStatus == null || processingStatus.trim().isEmpty()) {
            throw new IllegalArgumentException("O status de processamento é obrigatório para registrar a auditoria.");
        }

        this.equipmentCode = equipmentCode;
        this.category = category;
        this.processingStatus = processingStatus;
        this.rawPayload = rawPayload;
    }

    public void registerFailure(String errorMessage) {
        this.systemMessage = errorMessage;
    }
}