package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.SavingChallenge; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface SavingChallengeRepository extends JpaRepository<SavingChallenge,Long>{ List<SavingChallenge> findByUserIdOrderByCreatedAtDesc(Long userId); Optional<SavingChallenge> findByIdAndUserId(Long id,Long userId); }
