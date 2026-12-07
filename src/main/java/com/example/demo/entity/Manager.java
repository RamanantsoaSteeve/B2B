package com.example.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "managers")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@PrimaryKeyJoinColumn(name = "id")
public class Manager extends AppUser {

    @Column(name = "personal_phone", nullable = false, length = 25)
    private String personalPhone;

    @Column(name = "service_name", nullable = false, length = 120)
    private String serviceName;

    @Column(name = "location", nullable = false, length = 120)
    private String location;

    @Column(name = "country", nullable = false, length = 80)
    private String country;

    @Enumerated(EnumType.STRING)
    @Column(name = "manager_status", nullable = false, length = 30)
    private ManagerStatus status = ManagerStatus.PENDING;

    public Manager(
            String fullName,
            String email,
            String passwordHash,
            String personalPhone,
            String serviceName,
            String location,
            String country,
            ManagerStatus status) {
        super(fullName, email, passwordHash);
        this.personalPhone = personalPhone;
        this.serviceName = serviceName;
        this.location = location;
        this.country = country;
        this.status = status;
    }
}