package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.IncomeSource; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface IncomeSourceRepository extends JpaRepository<IncomeSource,Long>{ List<IncomeSource> findByUserIdOrderByCreatedAtDesc(Long userId); Optional<IncomeSource> findByIdAndUserId(Long id,Long userId); }
