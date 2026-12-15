package com.rupeeflow.backend.service;

import com.rupeeflow.backend.dto.response.CoreDtos.IncomeComparisonResponse;
import com.rupeeflow.backend.dto.response.CoreDtos.IncomeSourceComparison;
import com.rupeeflow.backend.entity.IncomeSource;
import com.rupeeflow.backend.enums.IncomeFrequency;
import com.rupeeflow.backend.enums.TransactionType;
import com.rupeeflow.backend.exception.BadRequestException;
import com.rupeeflow.backend.repository.IncomeSourceRepository;
import com.rupeeflow.backend.repository.TransactionRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class IncomeComparisonService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal SEVEN = BigDecimal.valueOf(7);

    private final AuthService auth;
    private final IncomeSourceRepository incomeSources;
    private final TransactionRepository transactions;

    public IncomeComparisonService(AuthService auth, IncomeSourceRepository incomeSources, TransactionRepository transactions) {
        this.auth = auth;
        this.incomeSources = incomeSources;
        this.transactions = transactions;
    }

    public IncomeComparisonResponse compare(Authentication authentication, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        if (from == null && to == null) {
            from = today.withDayOfMonth(1);
            to = today;
        } else if (from == null || to == null) {
            throw new BadRequestException("Both from and to dates are required");
        }
        if (to.isBefore(from)) throw new BadRequestException("The end date must not be before the start date");
        if (to.isAfter(today)) throw new BadRequestException("Income comparison dates cannot include future days");

        Long userId = auth.currentUser(authentication.getName()).getId();
        Map<Long, BigDecimal> actualBySource = new HashMap<>();
        for (Object[] row : transactions.sumByIncomeSource(userId, TransactionType.INCOME, from, to)) {
            actualBySource.put(((Number) row[0]).longValue(), (BigDecimal) row[1]);
        }

        List<IncomeSourceComparison> sourceRows = new ArrayList<>();
        for (IncomeSource source : incomeSources.findByUserIdOrderByCreatedAtDesc(userId)) {
            BigDecimal actual = money(actualBySource.getOrDefault(source.getId(), BigDecimal.ZERO));
            String expectedStatus;
            BigDecimal expected = null;
            BigDecimal difference = null;
            if (!source.isActive()) {
                expectedStatus = "INACTIVE";
            } else if (source.getFrequency() == IncomeFrequency.IRREGULAR) {
                expectedStatus = "IRREGULAR";
            } else if (source.getExpectedAmount() == null) {
                expectedStatus = "NOT_CONFIGURED";
            } else {
                expectedStatus = "AVAILABLE";
                expected = expectedIncome(source, from, to);
                difference = money(actual.subtract(expected));
            }
            sourceRows.add(new IncomeSourceComparison(source.getId(), source.getSourceName(), source.getFrequency(),
                    source.isActive(), source.getExpectedAmount(), expected, actual, difference, expectedStatus));
        }

        return new IncomeComparisonResponse(from, to,
                money(transactions.sumByType(userId, TransactionType.INCOME, from, to)),
                money(transactions.sumUnassignedByType(userId, TransactionType.INCOME, from, to)),
                sourceRows);
    }

    private BigDecimal expectedIncome(IncomeSource source, LocalDate from, LocalDate to) {
        BigDecimal amount = source.getExpectedAmount();
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        return switch (source.getFrequency()) {
            case DAILY -> money(amount.multiply(BigDecimal.valueOf(days)));
            case WEEKLY -> money(amount.multiply(BigDecimal.valueOf(days)).divide(SEVEN, 8, RoundingMode.HALF_UP));
            case MONTHLY -> monthlyExpected(amount, from, to);
            case IRREGULAR -> null;
        };
    }

    private BigDecimal monthlyExpected(BigDecimal amount, LocalDate from, LocalDate to) {
        BigDecimal total = BigDecimal.ZERO;
        LocalDate cursor = from;
        while (!cursor.isAfter(to)) {
            LocalDate monthEnd = cursor.withDayOfMonth(cursor.lengthOfMonth());
            LocalDate segmentEnd = monthEnd.isBefore(to) ? monthEnd : to;
            long segmentDays = ChronoUnit.DAYS.between(cursor, segmentEnd) + 1;
            total = total.add(amount.multiply(BigDecimal.valueOf(segmentDays))
                    .divide(BigDecimal.valueOf(cursor.lengthOfMonth()), 8, RoundingMode.HALF_UP));
            cursor = segmentEnd.plusDays(1);
        }
        return money(total);
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
