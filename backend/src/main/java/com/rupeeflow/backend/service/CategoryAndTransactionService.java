package com.rupeeflow.backend.service;
import com.rupeeflow.backend.dto.request.CoreDtos.*; import com.rupeeflow.backend.dto.response.CoreDtos.*; import com.rupeeflow.backend.entity.*; import com.rupeeflow.backend.enums.TransactionType; import com.rupeeflow.backend.exception.*; import com.rupeeflow.backend.repository.*;
import org.springframework.data.domain.*; import org.springframework.security.core.Authentication; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import java.math.*; import java.time.*; import java.util.*;
@Service
public class CategoryAndTransactionService {
 private final AuthService auth;private final CategoryRepository categories;private final IncomeSourceRepository incomeSources;private final TransactionRepository transactions;private final BillPaymentRepository billPayments;private final SplitExpenseRepository splits;private final SavingsContributionRepository contributions;
 private final OutstandingCashService outstandingCash;
 public CategoryAndTransactionService(AuthService auth,CategoryRepository categories,IncomeSourceRepository incomeSources,TransactionRepository transactions,BillPaymentRepository billPayments,SplitExpenseRepository splits,SavingsContributionRepository contributions,OutstandingCashService outstandingCash){this.auth=auth;this.categories=categories;this.incomeSources=incomeSources;this.transactions=transactions;this.billPayments=billPayments;this.splits=splits;this.contributions=contributions;this.outstandingCash=outstandingCash;}
 public List<CategoryResponse> categories(Authentication a){Long uid=auth.currentUser(a.getName()).getId();List<CategoryResponse> result=new ArrayList<>();for(Category c:categories.findByActiveTrueAndUserIdIsNull())result.add(new CategoryResponse(c.getId(),c.getName(),c.getType(),c.getIcon(),c.getColor(),c.isActive(),true));for(Category c:categories.findByActiveTrueAndUserId(uid))result.add(new CategoryResponse(c.getId(),c.getName(),c.getType(),c.getIcon(),c.getColor(),c.isActive(),false));return result;}
 @Transactional
 public CategoryResponse createCategory(Authentication a, CategoryRequest r) {
  Category category = new Category();
  category.setUser(auth.currentUser(a.getName()));
  return saveCategory(category, r);
 }
 @Transactional
 public CategoryResponse updateCategory(Authentication a, Long id, CategoryRequest r) {
  Long userId = auth.currentUser(a.getName()).getId();
  Category category = categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Category not found"));
  if (category.getUser() == null || !category.getUser().getId().equals(userId))
   throw new ForbiddenException("Only your own categories can be modified");
  return saveCategory(category, r);
 }
 private CategoryResponse saveCategory(Category category, CategoryRequest request) {
  if (categories.hasNameConflict(category.getUser().getId(), request.type(), request.name().trim(), category.getId()))
   throw new DuplicateResourceException("Category already exists");
  applyCategory(category, request);
  try {
   categories.saveAndFlush(category);
  } catch (org.springframework.dao.DataIntegrityViolationException ex) {
   // A concurrent writer can claim the name after the availability check.
   if (ex.getMostSpecificCause() instanceof java.sql.SQLException sql &&
       (("23000".equals(sql.getSQLState()) && sql.getErrorCode() == 1062) || "23505".equals(sql.getSQLState())))
    throw new DuplicateResourceException("Category already exists");
   throw ex;
  }
  return toCategory(category, false);
 }
 @Transactional public void deleteCategory(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();Category c=categories.findById(id).orElseThrow(()->new ResourceNotFoundException("Category not found"));if(c.getUser()==null||!c.getUser().getId().equals(uid))throw new ForbiddenException("System categories cannot be modified");c.setActive(false);categories.save(c);}
 private void applyCategory(Category c,CategoryRequest r){c.setName(r.name().trim());c.setType(r.type());c.setIcon(r.icon());c.setColor(r.color());c.setActive(r.active());}
 private CategoryResponse toCategory(Category c,boolean system){return new CategoryResponse(c.getId(),c.getName(),c.getType(),c.getIcon(),c.getColor(),c.isActive(),system);}

 public Page<TransactionResponse> search(Authentication a,TransactionType type,Long categoryId,LocalDate from,LocalDate to,String search,int page,int size,String sort){Long uid=auth.currentUser(a.getName()).getId();if(page<0||size<1||!Set.of("id","transactionDate","createdAt","updatedAt","amount","type","description").contains(sort))throw new BadRequestException("Invalid transaction pagination or sort");if(from!=null&&to!=null&&from.isAfter(to))throw new BadRequestException("from must be on or before to");Pageable pageable=PageRequest.of(page,Math.min(size,100),Sort.by(Sort.Direction.DESC,sort).and(Sort.by(Sort.Direction.DESC,"id")));return transactions.search(uid,type,categoryId,from,to,search,pageable).map(this::toTransaction);}
 public TransactionResponse getTransaction(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();return toTransaction(transactions.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Transaction not found")));}
 @Transactional public TransactionResponse createTransaction(Authentication a,TransactionRequest r){User u=auth.currentUser(a.getName());if(r.amount().compareTo(BigDecimal.ZERO)<=0)throw new BadRequestException("Amount must be positive");Category c=categories.findById(r.categoryId()).orElseThrow(()->new ResourceNotFoundException("Category not found"));if(!c.isActive()||(c.getUser()!=null&&!c.getUser().getId().equals(u.getId())))throw new BadRequestException("Category is not available");if(c.getType()!=r.type())throw new BadRequestException("Category type does not match transaction type");IncomeSource src=null;if(r.incomeSourceId()!=null){src=incomeSources.findByIdAndUserId(r.incomeSourceId(),u.getId()).orElseThrow(()->new ResourceNotFoundException("Income source not found"));}Transaction t=new Transaction();t.setUser(u);t.setCategory(c);t.setIncomeSource(src);t.setType(r.type());t.setAmount(r.amount().setScale(2,RoundingMode.HALF_UP));t.setDescription(r.description());t.setTransactionDate(r.transactionDate());transactions.save(t);return toTransaction(t);}
 @Transactional public TransactionResponse updateTransaction(Authentication a,Long id,TransactionRequest r){Long uid=auth.currentUser(a.getName()).getId();Transaction t=transactions.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Transaction not found"));if(billPayments.findByTransactionId(id).isPresent()||splits.findByTransactionId(id).isPresent())throw new BadRequestException("Linked transaction cannot be modified");Category c=categories.findById(r.categoryId()).orElseThrow(()->new ResourceNotFoundException("Category not found"));if(!c.isActive()||(c.getUser()!=null&&!c.getUser().getId().equals(uid)))throw new BadRequestException("Category is not available");if(c.getType()!=r.type())throw new BadRequestException("Category type does not match transaction type");t.setAmount(r.amount().setScale(2,RoundingMode.HALF_UP));t.setCategory(c);t.setType(r.type());t.setDescription(r.description());t.setTransactionDate(r.transactionDate());if(r.incomeSourceId()!=null)t.setIncomeSource(incomeSources.findByIdAndUserId(r.incomeSourceId(),uid).orElseThrow(()->new ResourceNotFoundException("Income source not found")));else t.setIncomeSource(null);transactions.save(t);return toTransaction(t);}
 @Transactional public void deleteTransaction(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();Transaction t=transactions.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Transaction not found"));if(billPayments.findByTransactionId(id).isPresent()||splits.findByTransactionId(id).isPresent())throw new BadRequestException("Linked transaction cannot be deleted");transactions.delete(t);}
 private TransactionResponse toTransaction(Transaction t){return new TransactionResponse(t.getId(),t.getType(),t.getAmount(),t.getCategory().getId(),t.getCategory().getName(),t.getIncomeSource()==null?null:t.getIncomeSource().getId(),t.getIncomeSource()==null?null:t.getIncomeSource().getSourceName(),t.getDescription(),t.getTransactionDate());}
 public DashboardSummary dashboard(Authentication a,LocalDate from,LocalDate to){
  Long uid=auth.currentUser(a.getName()).getId();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  if(from==null)from=today.withDayOfMonth(1);
  if(to==null)to=today;
  if(to.isBefore(from))throw new BadRequestException("from must be on or before to");
  Map<TransactionType,BigDecimal> periodTotals=totals(transactions.sumByTypeBetweenDates(uid,from,to));
  BigDecimal periodIncome=money(periodTotals.getOrDefault(TransactionType.INCOME,BigDecimal.ZERO));
  BigDecimal periodExpenses=money(periodTotals.getOrDefault(TransactionType.EXPENSE,BigDecimal.ZERO));
  BigDecimal periodSavings=money(contributions.sumByUserBetweenDates(uid,from,to));
  Map<TransactionType,BigDecimal> currentTotals=totals(transactions.sumByTypeThroughDate(uid,today));
  BigDecimal currentCash=money(currentTotals.getOrDefault(TransactionType.INCOME,BigDecimal.ZERO)
    .subtract(currentTotals.getOrDefault(TransactionType.EXPENSE,BigDecimal.ZERO)).add(outstandingCash.adjustment(uid)));
  BigDecimal currentAllocated=money(contributions.sumByUserThroughDate(uid,today));
  return new DashboardSummary(periodIncome,periodExpenses,money(periodIncome.subtract(periodExpenses)),
    periodSavings,currentCash,currentAllocated,money(currentCash.subtract(currentAllocated)));
 }
 private Map<TransactionType,BigDecimal> totals(List<Object[]> rows){Map<TransactionType,BigDecimal> totals=new EnumMap<>(TransactionType.class);for(Object[] row:rows)totals.put((TransactionType)row[0],(BigDecimal)row[1]);return totals;}
 public List<SpendingBreakdown> spending(Authentication a,LocalDate from,LocalDate to){
  Long uid=auth.currentUser(a.getName()).getId();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  if(from==null)from=today.withDayOfMonth(1);
  if(to==null)to=today;
  if(to.isBefore(from))throw new BadRequestException("from must be on or before to");
  List<SpendingBreakdown> result=new ArrayList<>();
  for(Object[] r:transactions.spendingByCategory(uid,from,to))
   result.add(new SpendingBreakdown(((Number)r[0]).longValue(),(String)r[1],money((BigDecimal)r[2])));
  return result;
 }
 private BigDecimal money(BigDecimal amount){return amount.setScale(2,RoundingMode.HALF_UP);}
 public List<TransactionResponse> recent(Authentication a){Long uid=auth.currentUser(a.getName()).getId();return transactions.findTop10ByUserIdOrderByTransactionDateDescCreatedAtDesc(uid).stream().map(this::toTransaction).toList();}
}
