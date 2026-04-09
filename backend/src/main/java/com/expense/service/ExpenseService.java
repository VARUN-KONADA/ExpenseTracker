package com.expense.service;

import com.expense.model.Expense;
import com.expense.repository.ExpenseRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ExpenseService {

    @Autowired
    private ExpenseRepository expenseRepository;

    public List<Expense> getExpensesByUserId(int userId) {
        return expenseRepository.findByUserId(userId);
    }

    public List<Expense> getExpensesByUserIdAndMonth(int userId, int year, int month) {
        return expenseRepository.findByUserIdAndMonth(userId, year, month);
    }

    public Expense addExpense(Expense expense) {
        return expenseRepository.save(expense);
    }

    public void deleteExpense(int id) {
        expenseRepository.deleteById(id);
    }

    public Map<String, Double> getMonthlyReport(int userId, int year, int month) {
        List<Expense> expenses = expenseRepository.findByUserIdAndMonth(userId, year, month);
        
        // Group expenses by category
        Map<String, Double> categoryTotals = new HashMap<>();
        for (Expense expense : expenses) {
            String category = expense.getCategory();
            double amount = expense.getAmount();
            categoryTotals.put(category, categoryTotals.getOrDefault(category, 0.0) + amount);
        }
        
        return categoryTotals;
    }

    public double getTotalSpending(int userId, int year, int month) {
        return expenseRepository.getTotalByUserIdAndMonth(userId, year, month);
    }
}
