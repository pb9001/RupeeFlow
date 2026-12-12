package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.SplitParticipant; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface SplitParticipantRepository extends JpaRepository<SplitParticipant,Long>{ List<SplitParticipant> findBySplitExpenseId(Long splitExpenseId); @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) Optional<SplitParticipant> findByIdAndSplitExpenseId(Long id,Long splitExpenseId); }
