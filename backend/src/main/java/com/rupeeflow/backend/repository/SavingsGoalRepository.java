package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.SavingsGoal; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface SavingsGoalRepository extends JpaRepository<SavingsGoal,Long>{ List<SavingsGoal> findByUserIdOrderByCreatedAtDesc(Long userId); Optional<SavingsGoal> findByIdAndUserId(Long id,Long userId); }
