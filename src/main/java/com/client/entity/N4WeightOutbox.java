package com.client.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Fila de resiliência (Outbox).
 * Guarda as pesagens finalizadas pelo PLC para garantir a entrega ao N4 mesmo se houver queda de rede.
 */
@Entity
@Table(name = "n4_weight_outbox")
public class N4WeightOutbox extends PanacheEntityBase {

    public enum Status {
        PENDING,
        SENT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "event_id", length = 50, nullable = false)
    public String eventId;

    @Column(name = "equipment_code", length = 50, nullable = false)
    public String equipmentCode;

    @Column(name = "container_id", length = 50)
    public String containerId;

    @Column(name = "weigh_value")
    public Double weighValue;

    @Column(name = "weigh_mode", length = 20)
    public String weighMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    public Status status;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    public LocalDateTime createdAt;

    @Column(name = "sent_at")
    public LocalDateTime sentAt;

    public N4WeightOutbox() {
    }

    public N4WeightOutbox(String eventId, String equipmentCode, String containerId, Double weighValue, String weighMode) {
        if (eventId == null || eventId.trim().isEmpty()) {
            throw new IllegalArgumentException("ID do evento obrigatório para criação na Outbox.");
        }
        if (equipmentCode == null || equipmentCode.trim().isEmpty()) {
            throw new IllegalArgumentException("Código do equipamento obrigatório para criação na Outbox.");
        }

        this.eventId = eventId;
        this.equipmentCode = equipmentCode;
        this.containerId = containerId;
        this.weighValue = weighValue;
        this.weighMode = weighMode;
        this.status = Status.PENDING;
    }

    public void markAsSent() {
        this.status = Status.SENT;
        this.sentAt = LocalDateTime.now();
    }
}