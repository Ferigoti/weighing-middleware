package com.client.entity;

import com.client.security.CryptoConverter;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Configurações de rede e segurança de cada RTG.
 * Mapeia os nomes lógicos do Java para os endereços físicos da memória do PLC.
 */
@Entity
@Table(name = "rtg_config")
public class RtgConfig extends PanacheEntityBase {

    @Id
    @Column(name = "equipment_code")
    public String equipmentCode;

    @Column(name = "opc_endpoint", nullable = false)
    public String opcEndpoint;

    @Column(name = "opc_namespace", nullable = false)
    public Integer opcNamespace;

    @Column(name = "security_policy", nullable = false)
    public String securityPolicy;

    @Column(name = "is_active", columnDefinition = "boolean default true")
    public Boolean active = true;

    @Convert(converter = CryptoConverter.class)
    @Column(name = "keystore_base64", columnDefinition = "TEXT")
    public String keystoreBase64;

    @Convert(converter = CryptoConverter.class)
    @Column(name = "keystore_password")
    public String keystorePassword;

    // Dicionário dinâmico de tags OPC-UA.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "rtg_tags",
            joinColumns = @JoinColumn(name = "equipment_code", referencedColumnName = "equipment_code")
    )
    @MapKeyColumn(name = "logical_name")
    @Column(name = "tag_address")
    public Map<String, String> tags = new HashMap<>();

    public static RtgConfig findByEquipment(String equipmentCode) {
        if (equipmentCode == null || equipmentCode.trim().isEmpty()) {
            throw new IllegalArgumentException("Código do equipamento obrigatório para buscar a configuração.");
        }
        return find("equipmentCode", equipmentCode).firstResult();
    }
}