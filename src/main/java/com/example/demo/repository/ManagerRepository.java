package com.example.demo.repository;

import com.example.demo.entity.Manager;
import com.example.demo.entity.ManagerStatus;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ManagerRepository extends JpaRepository<Manager, UUID> {
    List<Manager> findAllByStatus(ManagerStatus status);
}