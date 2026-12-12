package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.ChallengeEntry; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface ChallengeEntryRepository extends JpaRepository<ChallengeEntry,Long>{ List<ChallengeEntry> findByChallengeIdOrderByDayNumberAsc(Long challengeId); Optional<ChallengeEntry> findByIdAndChallengeId(Long id,Long challengeId); Optional<ChallengeEntry> findByChallengeIdAndDayNumber(Long challengeId,Integer dayNumber); }
