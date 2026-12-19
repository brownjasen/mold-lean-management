package com.mold.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "machine_schedule_lock")
public class MachineScheduleLock {

    @Id
    @Column(name = "machine_code", length = 50)
    private String machineCode;
}
