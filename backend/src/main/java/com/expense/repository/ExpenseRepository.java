package com.expense.repository;

import com.expense.model.Expense;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class ExpenseRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Expense> findByUserId(int userId) {
        String sql = "SELECT * FROM expenses WHERE user_id = ? ORDER BY date DESC";
        return jdbcTemplate.query(sql, new ExpenseRowMapper(), userId);
    }

    public List<Expense> findByUserIdAndMonth(int userId, int year, int month) {
        String sql = "SELECT * FROM expenses WHERE user_id = ? AND strftime('%Y', date) = ? AND strftime('%m', date) = ? ORDER BY date DESC";
        String yearStr = String.valueOf(year);
        String monthStr = String.format("%02d", month);
        return jdbcTemplate.query(sql, new ExpenseRowMapper(), userId, yearStr, monthStr);
    }

    public Expense save(Expense expense) {
        String sql = "INSERT INTO expenses (user_id, amount, category, description, date) VALUES (?, ?, ?, ?, ?)";
        jdbcTemplate.update(sql, expense.getUserId(), expense.getAmount(), expense.getCategory(), 
                          expense.getDescription(), expense.getDate());
        
        // Get the last inserted expense
        String getSql = "SELECT * FROM expenses WHERE user_id = ? ORDER BY id DESC LIMIT 1";
        return jdbcTemplate.queryForObject(getSql, new ExpenseRowMapper(), expense.getUserId());
    }

    public void deleteById(int id) {
        String sql = "DELETE FROM expenses WHERE id = ?";
        jdbcTemplate.update(sql, id);
    }

    public double getTotalByUserIdAndMonth(int userId, int year, int month) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE user_id = ? AND strftime('%Y', date) = ? AND strftime('%m', date) = ?";
        String yearStr = String.valueOf(year);
        String monthStr = String.format("%02d", month);
        return jdbcTemplate.queryForObject(sql, Double.class, userId, yearStr, monthStr);
    }

    private static class ExpenseRowMapper implements RowMapper<Expense> {
        @Override
        public Expense mapRow(ResultSet rs, int rowNum) throws SQLException {
            Expense expense = new Expense();
            expense.setId(rs.getInt("id"));
            expense.setUserId(rs.getInt("user_id"));
            expense.setAmount(rs.getDouble("amount"));
            expense.setCategory(rs.getString("category"));
            expense.setDescription(rs.getString("description"));
            expense.setDate(rs.getString("date"));
            return expense;
        }
    }
}
