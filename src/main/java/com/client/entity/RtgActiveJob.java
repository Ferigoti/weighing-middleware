package com.client.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Trava de segurança (Mutex) física do equipamento.
 * Garante que o sistema nunca envie dois comandos simultâneos para a mesma máquina.
 */
@Entity
@Table(name = "rtg_active_job")
public class RtgActiveJob extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    // Unique impede a concorrência diretamente no banco de dados.
    @Column(name = "equipment_code", length = 50, unique = true, nullable = false)
    public String equipmentCode;

    @Column(name = "unit_id", length = 50)
    public String unitId;

    @Column(name = "current_status", length = 50, nullable = false)
    public String currentStatus;

    @Column(name = "started_at", nullable = false, updatable = false)
    public LocalDateTime startedAt;

    @Column(name = "last_updated_at", nullable = false)
    public LocalDateTime lastUpdatedAt;

    @Column(name = "event_id", length = 50)
    public String eventId;

    @Column(name = "weigh_mode", length = 20)
    public String weighMode;

    public RtgActiveJob() {}

    public RtgActiveJob(String equipmentCode, String unitId, String currentStatus, String eventId, String weighMode) {
        this.equipmentCode = equipmentCode;
        this.unitId = unitId;
        this.currentStatus = currentStatus;
        this.eventId = eventId;
        this.weighMode = weighMode;
    }

    @PrePersist
    protected void onCreate() {
        this.startedAt = LocalDateTime.now();
        this.lastUpdatedAt = this.startedAt;
    }

    @PreUpdate
    protected void onUpdate() {
        this.lastUpdatedAt = LocalDateTime.now();
    }

    public static RtgActiveJob findByEquipment(String equipmentCode) {
        if (equipmentCode == null || equipmentCode.trim().isEmpty()) {
            throw new IllegalArgumentException("Código do equipamento obrigatório para buscar a trava de operação.");
        }
        return find("equipmentCode", equipmentCode).firstResult();
    }
}