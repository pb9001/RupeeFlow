package com.rupeeflow.backend.controller;
import com.rupeeflow.backend.dto.request.CoreDtos.*; import com.rupeeflow.backend.dto.response.CoreDtos.*; import com.rupeeflow.backend.enums.TransactionType; import com.rupeeflow.backend.service.CategoryAndTransactionService; import jakarta.validation.Valid; import org.springframework.data.domain.Page; import org.springframework.format.annotation.DateTimeFormat; import org.springframework.http.*; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*;
import java.time.LocalDate; import java.util.List;
@RestController
public class CategoryTransactionController {
 private final CategoryAndTransactionService service;
 public CategoryTransactionController(CategoryAndTransactionService service){this.service=service;}
 @GetMapping("/api/categories") public List<CategoryResponse> categories(Authentication a){return service.categories(a);}
 @PostMapping("/api/categories") public ResponseEntity<CategoryResponse> createCategory(Authentication a,@Valid @RequestBody CategoryRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.createCategory(a,r));}
 @PutMapping("/api/categories/{id}") public CategoryResponse updateCategory(Authentication a,@PathVariable Long id,@Valid @RequestBody CategoryRequest r){return service.updateCategory(a,id,r);}
 @DeleteMapping("/api/categories/{id}") public ResponseEntity<Void> deleteCategory(Authentication a,@PathVariable Long id){service.deleteCategory(a,id);return ResponseEntity.noContent().build();}
 @GetMapping("/api/transactions") public Page<TransactionResponse> transactions(Authentication a,@RequestParam(required=false)TransactionType type,@RequestParam(required=false)Long categoryId,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate from,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate to,@RequestParam(required=false)String search,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestParam(defaultValue="transactionDate")String sort){return service.search(a,type,categoryId,from,to,search,page,size,sort);}
 @GetMapping("/api/transactions/{id}") public TransactionResponse transaction(Authentication a,@PathVariable Long id){return service.getTransaction(a,id);}
 @PostMapping("/api/transactions") public ResponseEntity<TransactionResponse> createTransaction(Authentication a,@Valid @RequestBody TransactionRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.createTransaction(a,r));}
 @PutMapping("/api/transactions/{id}") public TransactionResponse updateTransaction(Authentication a,@PathVariable Long id,@Valid @RequestBody TransactionRequest r){return service.updateTransaction(a,id,r);}
 @DeleteMapping("/api/transactions/{id}") public ResponseEntity<Void> deleteTransaction(Authentication a,@PathVariable Long id){service.deleteTransaction(a,id);return ResponseEntity.noContent().build();}
 @GetMapping("/api/dashboard/summary") public DashboardSummary summary(Authentication a,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate from,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate to){return service.dashboard(a,from,to);}
 @GetMapping("/api/dashboard/recent-transactions") public List<TransactionResponse> recent(Authentication a){return service.recent(a);}
 @GetMapping("/api/dashboard/spending-breakdown") public List<SpendingBreakdown> spending(Authentication a,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate from,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate to){return service.spending(a,from,to);}
}
