package com.rupeeflow.backend.service;

import com.rupeeflow.backend.dto.response.AdvancedDtos.AllowanceResponse;
import com.rupeeflow.backend.dto.response.AdvancedDtos.BillResponse;
import com.rupeeflow.backend.dto.response.AdvancedDtos.BudgetResponse;
import com.rupeeflow.backend.dto.response.CoreDtos.FinancialInsight;
import com.rupeeflow.backend.dto.response.CoreDtos.IncomeComparisonResponse;
import com.rupeeflow.backend.dto.response.CoreDtos.IncomeSourceComparison;
import com.rupeeflow.backend.entity.FinancialProfile;
import com.rupeeflow.backend.enums.AllowanceConstraint;
import com.rupeeflow.backend.enums.Occupation;
import com.rupeeflow.backend.enums.BillDueStatus;
import com.rupeeflow.backend.enums.TransactionType;
import com.rupeeflow.backend.repository.CategoryRepository;
import com.rupeeflow.backend.repository.FinancialProfileRepository;
import com.rupeeflow.backend.repository.TransactionRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class FinancialInsightService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal CATEGORY_SHARE_THRESHOLD = BigDecimal.valueOf(30);
    private static final int MAX_INSIGHTS = 5;

    private final AuthService auth;
    private final FinancialProfileRepository profiles;
    private final TransactionRepository transactions;
    private final CategoryRepository categories;
    private final IncomeComparisonService incomeComparison;
    private final AdvancedFinancialService advanced;

    public FinancialInsightService(AuthService auth, FinancialProfileRepository profiles,
                                   TransactionRepository transactions, CategoryRepository categories,
                                   IncomeComparisonService incomeComparison, AdvancedFinancialService advanced) {
        this.auth = auth;
        this.profiles = profiles;
        this.transactions = transactions;
        this.categories = categories;
        this.incomeComparison = incomeComparison;
        this.advanced = advanced;
    }

    public List<FinancialInsight> insights(Authentication authentication) {
        Long userId = auth.currentUser(authentication.getName()).getId();
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        LocalDate from = today.withDayOfMonth(1);
        Occupation occupation = profiles.findByUserId(userId).map(FinancialProfile::getOccupation).orElse(Occupation.OTHER);
        String context = occupationContext(occupation);

        BigDecimal periodIncome = money(transactions.sumByType(userId, TransactionType.INCOME, from, today));
        BigDecimal periodExpenses = money(transactions.sumByType(userId, TransactionType.EXPENSE, from, today));
        AllowanceResponse allowance = advanced.allowance(authentication, null, null);
        BigDecimal currentCash = money(allowance.currentCashBalance());
        BigDecimal allocated = money(allowance.currentAllocatedSavings());
        BigDecimal available = money(currentCash.subtract(allocated));

        List<FinancialInsight> result = new ArrayList<>();
        if (available.signum() < 0) {
            if (currentCash.signum() >= 0 && allocated.compareTo(currentCash) > 0) {
                BigDecimal excess = allocated.subtract(currentCash);
                result.add(insight("SAVINGS_EXCEED_CASH", "Allocated savings exceed current cash",
                        context + "current allocations of " + inr(allocated) + " exceed cash of " + inr(currentCash)
                                + " by " + inr(excess) + ". Current available cash is " + inr(available) + ".",
                        "URGENT", "/allowance", from, today));
            } else {
                result.add(insight("NEGATIVE_AVAILABLE_CASH", "Current available cash is negative",
                        context + "recorded income and expenses leave " + inr(available)
                                + " available after savings allocations. Review recent transactions and allocations.",
                        "URGENT", "/transactions", from, today));
            }
        }

        List<BudgetResponse> activeBudgets = advanced.budgets(authentication).stream()
                .filter(b -> !b.startDate().isAfter(today) && !b.endDate().isBefore(today))
                .sorted(Comparator.comparing(BudgetResponse::remaining))
                .toList();
        for (BudgetResponse budget : activeBudgets) {
            if (result.size() >= 3) break;
            BigDecimal threshold = budget.limitAmount().multiply(BigDecimal.valueOf(budget.warningPercentage()))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            String scope = budget.categoryId() == null ? "overall" : "category";
            String label = budget.name() + " (" + scope + " budget)";
            if (budget.remaining().signum() < 0) {
                result.add(insight("BUDGET_OVERSPENT_" + budget.id(), "Budget exceeded",
                        label + " is overspent by " + inr(budget.remaining().abs()) + " (" + budget.usagePercent()
                                + "% used of " + inr(budget.limitAmount()) + ").",
                        "URGENT", "/budgets", from, today));
            } else if (budget.remaining().signum() == 0) {
                result.add(insight("BUDGET_EXHAUSTED_" + budget.id(), "Budget fully used",
                        label + " has reached its limit of " + inr(budget.limitAmount()) + ".",
                        "WARNING", "/budgets", from, today));
            } else if (budget.spent().compareTo(threshold) >= 0) {
                result.add(insight("BUDGET_WARNING_" + budget.id(), "Budget warning threshold reached",
                        label + " has used " + inr(budget.spent()) + " of " + inr(budget.limitAmount())
                                + "; its configured warning starts at " + budget.warningPercentage() + "%.",
                        "WARNING", "/budgets", from, today));
            }
        }

        IncomeComparisonResponse comparison = incomeComparison.compare(authentication, from, today);
        comparison.sources().stream()
                .filter(source -> "AVAILABLE".equals(source.expectedStatus()) && source.difference() != null
                        && source.difference().signum() < 0)
                .limit(2)
                .forEach(source -> result.add(incomeShortfall(source, context, from, today)));

        if (periodExpenses.signum() > 0 && result.size() < MAX_INSIGHTS) {
            Object[] largest = transactions.spendingByCategory(userId, from, today).stream()
                    .max(Comparator.comparing(row -> (BigDecimal) row[2]))
                    .orElse(null);
            if (largest != null) {
                Long categoryId = ((Number) largest[0]).longValue();
                BigDecimal categorySpend = (BigDecimal) largest[2];
                BigDecimal share = categorySpend.multiply(BigDecimal.valueOf(100))
                        .divide(periodExpenses, 1, RoundingMode.HALF_UP);
                boolean budgetAlreadySignals = activeBudgets.stream().anyMatch(b -> categoryId.equals(b.categoryId())
                        && (b.remaining().signum() <= 0 || b.spent().compareTo(b.limitAmount()
                        .multiply(BigDecimal.valueOf(b.warningPercentage())).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)) >= 0));
                if (!budgetAlreadySignals && share.compareTo(CATEGORY_SHARE_THRESHOLD) >= 0) {
                    result.add(insight("CATEGORY_SPEND_" + categoryId, "High share of spending",
                            context + "the " + largest[1] + " category accounts for " + share.toPlainString()
                                    + "% of this month's recorded expenses (" + inr(categorySpend) + " of "
                                    + inr(periodExpenses) + ").",
                            "INFO", "/analytics", from, today));
                }
            }
        }

        if (allowance.limitingConstraint() == AllowanceConstraint.NO_ACTIVE_BUDGET
                && (periodIncome.signum() > 0 || periodExpenses.signum() > 0)) {
            result.add(insight("NO_ACTIVE_BUDGET", "No active budget applies today",
                    "A budget-based daily allowance cannot be calculated until an overall or category budget covers today.",
                    "INFO", "/budgets", from, today));
        } else if (allowance.limitingConstraint() == AllowanceConstraint.AVAILABLE_CASH
                && allowance.allowance().signum() > 0 && allowance.remainingBudget().signum() > 0) {
            BigDecimal budgetPace = allowance.remainingBudget().divide(BigDecimal.valueOf(allowance.remainingDays()), 2, RoundingMode.HALF_UP);
            result.add(insight("CASH_LIMITED_ALLOWANCE", "Available cash limits daily allowance",
                    "Current available cash caps the allowance at " + inr(allowance.allowance())
                            + " per day, below the remaining-budget pace of " + inr(budgetPace) + ".",
                    "INFO", "/allowance", from, today));
        }

        List<BillResponse> activeBills = advanced.billList(authentication).stream()
                .filter(BillResponse::active)
                .toList();
        List<BillResponse> overdueBills = activeBills.stream()
                .filter(b -> b.dueStatus() == BillDueStatus.OVERDUE).toList();
        if (!overdueBills.isEmpty()) {
            BigDecimal total = overdueBills.stream().map(BillResponse::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            result.add(insight("BILLS_OVERDUE", "Overdue bill obligations",
                    overdueBills.size() + " active bill" + (overdueBills.size() == 1 ? " is" : "s are")
                            + " overdue, totalling " + inr(total)
                            + ". This is planning information; only recorded payments reduce cash.",
                    "URGENT", "/bills", from, today));
        }
        LocalDate billWindowEnd = today.plusDays(7);
        List<BillResponse> dueSoon = activeBills.stream()
                .filter(b -> b.dueStatus() != BillDueStatus.OVERDUE)
                .filter(b -> !b.nextDueDate().isAfter(billWindowEnd))
                .toList();
        if (!dueSoon.isEmpty()) {
            BigDecimal total = dueSoon.stream().map(BillResponse::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            result.add(insight("BILLS_DUE_SOON", "Upcoming bill obligations",
                    dueSoon.size() + " active bill" + (dueSoon.size() == 1 ? "" : "s") + " totalling "
                            + inr(total) + " are due within 7 days. This is planning information and is not deducted from cash.",
                    "INFO", "/bills", from, today));
        }

        if (periodIncome.signum() == 0 && periodExpenses.signum() == 0 && result.isEmpty()) {
            result.add(insight("INSUFFICIENT_DATA", "More records needed for personalized insights",
                    insufficientDataMessage(occupation), "INFO", "/transactions", from, today));
        }
        return result.stream().limit(MAX_INSIGHTS).toList();
    }

    private FinancialInsight incomeShortfall(IncomeSourceComparison source, String context, LocalDate from, LocalDate to) {
        BigDecimal shortfall = source.difference().abs();
        return insight("INCOME_BELOW_EXPECTED_" + source.sourceId(), "Recorded income below expected",
                context + "income recorded for " + source.sourceName() + " is " + inr(source.actualIncome())
                        + ", " + inr(shortfall) + " below its expected-to-date amount of "
                        + inr(source.expectedIncome()) + ". This compares RupeeFlow records only.",
                "WARNING", "/profile", from, to);
    }

    private FinancialInsight insight(String id, String title, String message, String severity, String href, LocalDate from, LocalDate to) {
        return new FinancialInsight(id, title, message, severity, href, from + " to " + to);
    }

    private String occupationContext(Occupation occupation) {
        return switch (occupation) {
            case STUDENT -> "For your student profile, ";
            case PROFESSIONAL -> "For your professional profile, ";
            case BUSINESS_OWNER -> "For your business-owner profile, ";
            case FREELANCER -> "For your freelancer profile, ";
            case OTHER -> "For your profile, ";
        };
    }

    private String insufficientDataMessage(Occupation occupation) {
        return switch (occupation) {
            case STUDENT -> "Student spending insights need actual income or expense entries for this month; expected pocket money is not treated as received cash.";
            case PROFESSIONAL -> "Professional income and spending insights need actual transaction entries for this month; planned salary is not treated as received cash.";
            case BUSINESS_OWNER -> "Business cash-flow insights need recorded income or expense entries for this month; forecasts are not treated as cash.";
            case FREELANCER -> "Freelance cash-flow insights need recorded income or expense entries for this month; irregular income is not forecast.";
            case OTHER -> "Record actual income or expense entries to receive account-specific financial insights.";
        };
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String inr(BigDecimal amount) {
        return "₹" + money(amount).toPlainString();
    }
}
