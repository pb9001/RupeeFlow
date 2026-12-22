package com.rupeeflow.backend.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.rupeeflow.backend.entity.Budget;
import com.rupeeflow.backend.entity.IncomeSource;
import com.rupeeflow.backend.entity.Transaction;
import com.rupeeflow.backend.enums.TransactionType;
import com.rupeeflow.backend.exception.BadRequestException;
import com.rupeeflow.backend.repository.BudgetRepository;
import com.rupeeflow.backend.repository.IncomeSourceRepository;
import com.rupeeflow.backend.repository.SavingsContributionRepository;
import com.rupeeflow.backend.repository.TransactionRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AnalyticsAndReportService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final DateTimeFormatter GENERATED_AT = DateTimeFormatter.ofPattern("dd MMM uuuu HH:mm z");

    private final AuthService auth;
    private final TransactionRepository transactions;
    private final SavingsContributionRepository contributions;
    private final IncomeSourceRepository incomeSources;
    private final BudgetRepository budgets;
    private final OutstandingCashService outstandingCash;

    public AnalyticsAndReportService(AuthService auth, TransactionRepository transactions,
                                     SavingsContributionRepository contributions,
                                     IncomeSourceRepository incomeSources, BudgetRepository budgets, OutstandingCashService outstandingCash) {
        this.auth = auth;
        this.transactions = transactions;
        this.contributions = contributions;
        this.incomeSources = incomeSources;
        this.budgets = budgets;
        this.outstandingCash = outstandingCash;
    }

    public Map<String, Object> overview(Authentication authentication, LocalDate requestedFrom, LocalDate requestedTo) {
        LocalDate today = today();
        LocalDate defaultFrom = today.minusMonths(11).withDayOfMonth(1);
        DateRange range = resolveRange(requestedFrom, requestedTo, defaultFrom, today);
        Long userId = currentUserId(authentication);
        BigDecimal periodIncome = money(transactions.sumByType(userId, TransactionType.INCOME, range.from(), range.to()));
        BigDecimal periodExpenses = money(transactions.sumByType(userId, TransactionType.EXPENSE, range.from(), range.to()));
        BigDecimal periodSavings = money(contributions.sumByUserBetweenDates(userId, range.from(), range.to()));
        BigDecimal currentCash = money(transactions.sumByTypeThroughDate(userId, TransactionType.INCOME, today)
                .subtract(transactions.sumByTypeThroughDate(userId, TransactionType.EXPENSE, today)).add(outstandingCash.adjustment(userId)));
        BigDecimal currentAllocated = money(contributions.sumByUserThroughDate(userId, today));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("periodIncome", periodIncome);
        result.put("periodExpenses", periodExpenses);
        result.put("periodNetCashFlow", money(periodIncome.subtract(periodExpenses)));
        result.put("periodSavingsContributions", periodSavings);
        result.put("currentCashBalance", currentCash);
        result.put("currentAllocatedSavings", currentAllocated);
        result.put("currentAvailableCash", money(currentCash.subtract(currentAllocated)));
        result.put("period", range.from() + " to " + range.to());
        result.put("from", range.from());
        result.put("to", range.to());
        result.put("incomeBySource", incomeBySource(userId, range.from(), range.to()));
        result.put("unassignedIncome", money(transactions.sumUnassignedByType(
                userId, TransactionType.INCOME, range.from(), range.to())));
        result.put("budgetUtilization", budgetUtilization(userId, range.from(), range.to(), today));
        return result;
    }

    public List<Map<String, Object>> monthly(Authentication authentication, LocalDate requestedFrom, LocalDate requestedTo) {
        LocalDate today = today();
        DateRange range = resolveRange(requestedFrom, requestedTo, today.minusMonths(11).withDayOfMonth(1), today);
        Long userId = currentUserId(authentication);
        List<Map<String, Object>> result = new ArrayList<>();

        LocalDate month = range.from().withDayOfMonth(1);
        LocalDate finalMonth = range.to().withDayOfMonth(1);
        while (!month.isAfter(finalMonth)) {
            LocalDate from = month.isBefore(range.from()) ? range.from() : month;
            LocalDate monthEnd = month.plusMonths(1).minusDays(1);
            LocalDate to = monthEnd.isAfter(range.to()) ? range.to() : monthEnd;
            BigDecimal income = money(transactions.sumByType(userId, TransactionType.INCOME, from, to));
            BigDecimal expenses = money(transactions.sumByType(userId, TransactionType.EXPENSE, from, to));
            BigDecimal savings = money(contributions.sumByUserBetweenDates(userId, from, to));

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", month.toString().substring(0, 7));
            row.put("income", income);
            row.put("expenses", expenses);
            row.put("net", money(income.subtract(expenses)));
            row.put("savingsContributions", savings);
            result.add(row);
            month = month.plusMonths(1);
        }
        return result;
    }

    public List<Map<String, Object>> categories(Authentication authentication, LocalDate requestedFrom, LocalDate requestedTo) {
        LocalDate today = today();
        DateRange range = resolveRange(requestedFrom, requestedTo, today.minusMonths(1).withDayOfMonth(1), today);
        Long userId = currentUserId(authentication);
        List<Object[]> rows = transactions.spendingByCategory(userId, range.from(), range.to());
        BigDecimal totalExpenses = rows.stream().map(row -> (BigDecimal) row[2])
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : rows) {
            BigDecimal amount = money((BigDecimal) row[2]);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("categoryId", ((Number) row[0]).longValue());
            item.put("categoryName", row[1]);
            item.put("amount", amount);
            item.put("percentage", totalExpenses.signum() == 0 ? BigDecimal.ZERO
                    : amount.multiply(ONE_HUNDRED).divide(totalExpenses, 2, RoundingMode.HALF_UP));
            result.add(item);
        }
        result.sort((left, right) -> ((BigDecimal) right.get("amount")).compareTo((BigDecimal) left.get("amount")));
        return result;
    }

    public List<Map<String, Object>> trends(Authentication authentication, LocalDate from, LocalDate to) {
        return monthly(authentication, from, to);
    }

    public List<String> insights(Authentication authentication) {
        Map<String, Object> overview = overview(authentication, null, null);
        BigDecimal income = (BigDecimal) overview.get("periodIncome");
        BigDecimal expenses = (BigDecimal) overview.get("periodExpenses");
        BigDecimal availableCash = (BigDecimal) overview.get("currentAvailableCash");
        List<String> result = new ArrayList<>();
        if (income.signum() == 0) return List.of("No income recorded in the current period.");
        if (expenses.compareTo(income.multiply(BigDecimal.valueOf(0.8))) > 0) {
            result.add("Expenses exceed 80% of income. Review discretionary spending.");
        }
        if (availableCash.signum() < 0) {
            result.add("Current available cash is negative after recorded expenses and savings allocations.");
        }
        if (result.isEmpty()) result.add("Your spending is within a healthy range. Continue tracking regularly.");
        return result;
    }

    public byte[] csv(Authentication authentication, LocalDate from, LocalDate to) throws IOException {
        Long userId = currentUserId(authentication);
        validateRange(from, to);
        List<Transaction> list = reportTransactions(userId, from, to);
        StringBuilder csv = new StringBuilder("Date,Type,Category,Description,Amount\n");
        for (Transaction transaction : list) {
            csv.append(csv(transaction.getTransactionDate().toString())).append(',')
                    .append(csv(transaction.getType().name())).append(',')
                    .append(csv(transaction.getCategory().getName())).append(',')
                    .append(csv(transaction.getDescription() == null ? "" : transaction.getDescription())).append(',')
                    .append(transaction.getAmount().toPlainString()).append('\n');
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] pdf(Authentication authentication, LocalDate from, LocalDate to) throws IOException {
        Long userId = currentUserId(authentication);
        validateRange(from, to);
        List<Transaction> list = reportTransactions(userId, from, to);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 42, 42);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, output);
            writer.setPageEvent(new ReportPageNumberEvent());
            document.addTitle("RupeeFlow Financial Report");
            document.open();

            Paragraph title = new Paragraph("RupeeFlow Financial Report",
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, new Color(22, 101, 69)));
            title.setSpacingAfter(4);
            document.add(title);
            document.add(new Paragraph("Clearer money choices, one step at a time.",
                    FontFactory.getFont(FontFactory.HELVETICA, 9, Color.GRAY)));
            document.add(new Paragraph("Reporting period: " + from + " to " + to));
            document.add(new Paragraph("Generated: " + ZonedDateTime.now(BUSINESS_ZONE).format(GENERATED_AT)));
            document.add(new Paragraph(" " ));

            BigDecimal income = money(transactions.sumByType(userId, TransactionType.INCOME, from, to));
            BigDecimal expenses = money(transactions.sumByType(userId, TransactionType.EXPENSE, from, to));
            BigDecimal savings = money(contributions.sumByUserBetweenDates(userId, from, to));
            BigDecimal currentCash = money(transactions.sumByTypeThroughDate(userId, TransactionType.INCOME, today())
                    .subtract(transactions.sumByTypeThroughDate(userId, TransactionType.EXPENSE, today())));
            BigDecimal currentAllocated = money(contributions.sumByUserThroughDate(userId, today()));
            PdfPTable summary = new PdfPTable(2);
            summary.setWidthPercentage(100);
            summary.setWidths(new float[]{3, 2});
            addHeader(summary, "Financial summary");
            addHeader(summary, "Amount (INR)");
            addSummaryRow(summary, "Recorded income", income);
            addSummaryRow(summary, "Recorded expenses", expenses);
            addSummaryRow(summary, "Net cash flow for period", income.subtract(expenses));
            addSummaryRow(summary, "Savings contributions (separate allocation)", savings);
            addSummaryRow(summary, "Current cash balance (through today)", currentCash);
            addSummaryRow(summary, "Current allocated savings (through today)", currentAllocated);
            addSummaryRow(summary, "Current available cash", currentCash.subtract(currentAllocated));
            document.add(summary);
            document.add(new Paragraph(" "));

            List<Map<String, Object>> categoryRows = categoryRows(userId, from, to);
            Paragraph categoryHeading = new Paragraph("Expense by category",
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12));
            categoryHeading.setSpacingAfter(5);
            document.add(categoryHeading);
            if (categoryRows.isEmpty()) {
                document.add(new Paragraph("No recorded expenses in this period."));
            } else {
                PdfPTable categoryTable = new PdfPTable(new float[]{4, 2, 1.5f});
                categoryTable.setWidthPercentage(100);
                categoryTable.setHeaderRows(1);
                addHeader(categoryTable, "Category");
                addHeader(categoryTable, "Amount (INR)");
                addHeader(categoryTable, "Share");
                for (Map<String, Object> row : categoryRows) {
                    categoryTable.addCell(String.valueOf(row.get("categoryName")));
                    categoryTable.addCell(((BigDecimal) row.get("amount")).toPlainString());
                    categoryTable.addCell(row.get("percentage") + "%");
                }
                document.add(categoryTable);
            }

            document.add(new Paragraph(" "));
            Paragraph transactionsHeading = new Paragraph("Transactions",
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12));
            transactionsHeading.setSpacingAfter(5);
            document.add(transactionsHeading);
            if (list.isEmpty()) {
                document.add(new Paragraph("No transactions found for this period. The summary above remains valid."));
            } else {
                PdfPTable table = new PdfPTable(new float[]{1.6f, 1.3f, 2.2f, 4.4f, 1.7f});
                table.setWidthPercentage(100);
                table.setHeaderRows(1);
                table.setSplitRows(true);
                addHeader(table, "Date");
                addHeader(table, "Type");
                addHeader(table, "Category");
                addHeader(table, "Description");
                addHeader(table, "Amount (INR)");
                for (Transaction transaction : list) {
                    table.addCell(transaction.getTransactionDate().toString());
                    table.addCell(transaction.getType().name());
                    table.addCell(wrapCell(transaction.getCategory().getName()));
                    table.addCell(wrapCell(transaction.getDescription() == null ? "" : transaction.getDescription()));
                    table.addCell(transaction.getAmount().toPlainString());
                }
                document.add(table);
            }
        } catch (DocumentException exception) {
            throw new IOException("Unable to create PDF", exception);
        } finally {
            document.close();
        }
        return output.toByteArray();
    }

    private List<Transaction> reportTransactions(Long userId, LocalDate from, LocalDate to) {
        return transactions.search(userId, null, null, from, to, null,
                Pageable.unpaged(Sort.by("transactionDate", "id").descending())).getContent();
    }

    private List<Map<String, Object>> categoryRows(Long userId, LocalDate from, LocalDate to) {
        List<Object[]> rows = transactions.spendingByCategory(userId, from, to);
        BigDecimal total = rows.stream().map(row -> (BigDecimal) row[2]).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : rows) {
            BigDecimal amount = money((BigDecimal) row[2]);
            Map<String, Object> category = new LinkedHashMap<>();
            category.put("categoryName", row[1]);
            category.put("amount", amount);
            category.put("percentage", total.signum() == 0 ? BigDecimal.ZERO
                    : amount.multiply(ONE_HUNDRED).divide(total, 2, RoundingMode.HALF_UP));
            result.add(category);
        }
        result.sort((left, right) -> ((BigDecimal) right.get("amount")).compareTo((BigDecimal) left.get("amount")));
        return result;
    }

    private List<Map<String, Object>> incomeBySource(Long userId, LocalDate from, LocalDate to) {
        Map<Long, BigDecimal> actualBySource = new LinkedHashMap<>();
        for (Object[] row : transactions.sumByIncomeSource(userId, TransactionType.INCOME, from, to)) {
            actualBySource.put(((Number) row[0]).longValue(), money((BigDecimal) row[1]));
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (IncomeSource source : incomeSources.findByUserIdOrderByCreatedAtDesc(userId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("sourceId", source.getId());
            item.put("sourceName", source.getSourceName());
            item.put("active", source.isActive());
            item.put("amount", actualBySource.getOrDefault(source.getId(), money(BigDecimal.ZERO)));
            result.add(item);
        }
        result.sort((left, right) -> String.valueOf(left.get("sourceName"))
                .compareToIgnoreCase(String.valueOf(right.get("sourceName"))));
        return result;
    }

    private List<Map<String, Object>> budgetUtilization(Long userId, LocalDate from, LocalDate to, LocalDate today) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Budget budget : budgets.findOverlapping(userId, from, to)) {
            LocalDate spendingThrough = budget.getEndDate().isBefore(today) ? budget.getEndDate() : today;
            BigDecimal spent = spendingThrough.isBefore(budget.getStartDate()) ? money(BigDecimal.ZERO)
                    : money(transactions.sumByScope(userId, TransactionType.EXPENSE,
                            budget.getCategory() == null ? null : budget.getCategory().getId(),
                            budget.getStartDate(), spendingThrough));
            BigDecimal limit = money(budget.getLimitAmount());
            String status = today.isBefore(budget.getStartDate()) ? "UPCOMING"
                    : today.isAfter(budget.getEndDate()) ? "EXPIRED" : "ACTIVE";
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("budgetId", budget.getId());
            item.put("name", budget.getName());
            item.put("categoryId", budget.getCategory() == null ? null : budget.getCategory().getId());
            item.put("scope", budget.getCategory() == null ? "OVERALL" : "CATEGORY");
            item.put("categoryName", budget.getCategory() == null ? "Overall budget" : budget.getCategory().getName());
            item.put("startDate", budget.getStartDate());
            item.put("endDate", budget.getEndDate());
            item.put("status", status);
            item.put("warningPercentage", budget.getWarningPercentage());
            item.put("spent", spent);
            item.put("limitAmount", limit);
            item.put("remainingAmount", limit.subtract(spent).max(BigDecimal.ZERO));
            item.put("utilizationPercentage", limit.signum() == 0 ? BigDecimal.ZERO
                    : spent.multiply(ONE_HUNDRED).divide(limit, 2, RoundingMode.HALF_UP));
            item.put("overspent", spent.compareTo(limit) > 0);
            result.add(item);
        }
        result.sort((left, right) -> ((LocalDate) right.get("startDate")).compareTo((LocalDate) left.get("startDate")));
        return result;
    }

    private void addSummaryRow(PdfPTable table, String label, BigDecimal amount) {
        table.addCell(label);
        table.addCell("INR " + money(amount).toPlainString());
    }

    private void addHeader(PdfPTable table, String label) {
        PdfPCell cell = new PdfPCell(new Phrase(label,
                FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE)));
        cell.setBackgroundColor(new Color(22, 101, 69));
        cell.setPadding(5);
        table.addCell(cell);
    }

    private PdfPCell wrapCell(String value) {
        PdfPCell cell = new PdfPCell(new Phrase(value, FontFactory.getFont(FontFactory.HELVETICA, 8)));
        cell.setNoWrap(false);
        cell.setPadding(4);
        return cell;
    }

    private Long currentUserId(Authentication authentication) {
        return auth.currentUser(authentication.getName()).getId();
    }

    private DateRange resolveRange(LocalDate requestedFrom, LocalDate requestedTo, LocalDate defaultFrom, LocalDate defaultTo) {
        if (requestedFrom == null && requestedTo == null) return new DateRange(defaultFrom, defaultTo);
        validateRange(requestedFrom, requestedTo);
        return new DateRange(requestedFrom, requestedTo);
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new BadRequestException("A valid from and to date range is required");
        }
        if (to.isAfter(today())) {
            throw new BadRequestException("Date ranges cannot include future days");
        }
    }

    private LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String csv(String value) {
        String trimmed = value.stripLeading();
        if ((!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0)
                || (!value.isEmpty() && Character.isISOControl(value.charAt(0)))) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private record DateRange(LocalDate from, LocalDate to) { }

    private static final class ReportPageNumberEvent extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            Phrase footer = new Phrase("RupeeFlow | Confidential financial report | Page " + writer.getPageNumber(),
                    FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY));
            Rectangle page = document.getPageSize();
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER, footer,
                    (page.getLeft() + page.getRight()) / 2, page.getBottom() + 18, 0);
        }
    }
}
