package com.nectar.alarm.workorder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TechnicianRepository extends JpaRepository<Technician, Long> {

    List<Technician> findAllByOrderByIdAsc();
}
