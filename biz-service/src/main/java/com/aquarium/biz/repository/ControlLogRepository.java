package com.aquarium.biz.repository;

import com.aquarium.biz.entity.ControlLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ControlLogRepository extends JpaRepository<ControlLog, Long> {
    List<ControlLog> findTop20ByOrderByCreatedAtDesc();
}
