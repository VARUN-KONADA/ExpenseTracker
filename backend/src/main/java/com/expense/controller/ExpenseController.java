package com.expense.controller;

import com.expense.model.Expense;
import com.expense.service.ExpenseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/expenses")
@CrossOrigin(origins = "*")
public class ExpenseController {

    @Autowired
    private ExpenseService expenseService;

    @GetMapping
    public ResponseEntity<List<Expense>> getExpenses(@RequestParam int userId) {
        List<Expense> expenses = expenseService.getExpensesByUserId(userId);
        return ResponseEntity.ok(expenses);
    }

    @PostMapping
    public ResponseEntity<Expense> addExpense(@RequestBody Expense expense) {
        Expense savedExpense = expenseService.addExpense(expense);
        return ResponseEntity.ok(savedExpense);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteExpense(@PathVariable int id) {
        expenseService.deleteExpense(id);
        return ResponseEntity.ok(Map.of("message", "Expense deleted successfully"));
    }

    @GetMapping("/report/monthly")
    public ResponseEntity<Map<String, Object>> getMonthlyReport(
            @RequestParam int userId,
            @RequestParam int year,
            @RequestParam int month) {
        
        Map<String, Double> categoryReport = expenseService.getMonthlyReport(userId, year, month);
        double total = expenseService.getTotalSpending(userId, year, month);
        
        Map<String, Object> response = new HashMap<>();
        response.put("categoryReport", categoryReport);
        response.put("total", total);
        response.put("year", year);
        response.put("month", month);
        
        return ResponseEntity.ok(response);
    }
}
