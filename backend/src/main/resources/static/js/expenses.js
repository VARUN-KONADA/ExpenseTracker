const API_BASE = 'http://localhost:8080/api';
let currentUser = JSON.parse(localStorage.getItem('user'));
let currentMonth = new Date().getMonth() + 1;
let currentYear = new Date().getFullYear();
let allTransactions = [];
let expenseChart = null;
let comparisonChart = null;

// Check auth
if (!currentUser) {
    window.location.href = 'index.html';
}

document.addEventListener('DOMContentLoaded', () => {
    initMonthSelector();
    loadDashboard();
    document.getElementById('userName').textContent = currentUser.username;
    
    // Set default date to today
    const today = new Date().toISOString().split('T')[0];
    document.getElementById('expenseDate').value = today;
    document.getElementById('incomeDate').value = today;
});

function initMonthSelector() {
    const monthNames = ['January', 'February', 'March', 'April', 'May', 'June', 
                        'July', 'August', 'September', 'October', 'November', 'December'];
    
    const monthSelect = document.getElementById('monthSelect');
    const yearSelect = document.getElementById('yearSelect');
    
    // Set months
    monthNames.forEach((name, i) => {
        const opt = document.createElement('option');
        opt.value = i + 1;
        opt.textContent = name;
        if (i + 1 === currentMonth) opt.selected = true;
        monthSelect.appendChild(opt);
    });
    
    // Set years (last 5 years)
    for (let y = currentYear - 2; y <= currentYear + 1; y++) {
        const opt = document.createElement('option');
        opt.value = y;
        opt.textContent = y;
        if (y === currentYear) opt.selected = true;
        yearSelect.appendChild(opt);
    }
    
    monthSelect.addEventListener('change', () => {
        currentMonth = parseInt(monthSelect.value);
        loadDashboard();
    });
    
    yearSelect.addEventListener('change', () => {
        currentYear = parseInt(yearSelect.value);
        loadDashboard();
    });
}

async function loadDashboard() {
    await Promise.all([
        loadStats(),
        loadTransactions(),
        loadBudgets(),
        loadCharts()
    ]);
}

async function loadStats() {
    try {
        const response = await fetch(`${API_BASE}/dashboard?userId=${currentUser.id}&month=${currentMonth}&year=${currentYear}`);
        const data = await response.json();
        
        document.getElementById('totalIncome').textContent = `$${data.totalIncome.toFixed(2)}`;
        document.getElementById('totalExpenses').textContent = `$${data.totalExpenses.toFixed(2)}`;
        document.getElementById('balance').textContent = `$${data.balance.toFixed(2)}`;
        
        // Update balance color
        const balanceEl = document.getElementById('balance');
        if (data.balance < 0) {
            balanceEl.style.color = 'var(--danger)';
        } else {
            balanceEl.style.color = 'var(--primary)';
        }
        
        // Budget status
        const budgets = data.budgets || {};
        const expenses = data.expensesByCategory || {};
        let overBudget = false;
        let budgetCount = 0;
        
        for (const [cat, limit] of Object.entries(budgets)) {
            const spent = expenses[cat] || 0;
            if (spent >= limit) {
                overBudget = true;
            }
            budgetCount++;
        }
        
        const statusEl = document.getElementById('budgetStatus');
        if (budgetCount === 0) {
            statusEl.textContent = 'Set Budget';
            statusEl.style.color = 'var(--gray-500)';
        } else if (overBudget) {
            statusEl.textContent = 'Over Budget!';
            statusEl.style.color = 'var(--danger)';
            showToast('Warning: Some categories are over budget!', 'warning');
        } else {
            statusEl.textContent = 'On Track';
            statusEl.style.color = 'var(--success)';
        }
        
    } catch (error) {
        console.error('Error loading stats:', error);
    }
}

async function loadTransactions() {
    try {
        const [expensesRes, incomeRes] = await Promise.all([
            fetch(`${API_BASE}/expenses?userId=${currentUser.id}`),
            fetch(`${API_BASE}/income?userId=${currentUser.id}`)
        ]);
        
        const expenses = await expensesRes.json();
        const income = await incomeRes.json();
        
        // Add type indicator
        const expensesWithType = expenses.map(e => ({...e, type: 'expense'}));
        const incomeWithType = income.map(i => ({...i, type: 'income'}));
        
        allTransactions = [...expensesWithType, ...incomeWithType].sort((a, b) => 
            new Date(b.date) - new Date(a.date)
        );
        
        renderTransactions('all');
        
    } catch (error) {
        console.error('Error loading transactions:', error);
    }
}

function renderTransactions(filter) {
    const list = document.getElementById('transactionList');
    const filtered = filter === 'all' ? allTransactions : 
                     allTransactions.filter(t => t.type === filter);
    
    if (filtered.length === 0) {
        list.innerHTML = `
            <div class="empty-state">
                <i class="fas fa-receipt"></i>
                <p>No ${filter === 'all' ? '' : filter + ' '}transactions yet</p>
                <p style="font-size: 0.875rem;">Add your first transaction to get started!</p>
            </div>
        `;
        return;
    }
    
    list.innerHTML = filtered.map(t => `
        <div class="transaction-item">
            <div class="transaction-icon ${t.type}">
                <i class="fas fa-${t.type === 'expense' ? 'arrow-up' : 'arrow-down'}"></i>
            </div>
            <div class="transaction-info">
                <div class="transaction-title">${escapeHtml(t.category || t.source)}</div>
                <div class="transaction-date">${formatDate(t.date)}${t.description ? ' • ' + escapeHtml(t.description) : ''}</div>
            </div>
            <div class="transaction-amount ${t.type}">
                ${t.type === 'expense' ? '-' : '+'}$${t.amount.toFixed(2)}
            </div>
            <div class="transaction-actions">
                <button onclick="deleteTransaction(${t.id}, '${t.type}')" title="Delete">
                    <i class="fas fa-trash"></i>
                </button>
            </div>
        </div>
    `).join('');
}

function filterTransactions(filter) {
    // Update tabs
    document.querySelectorAll('.transaction-list ~ .tabs .tab').forEach(tab => {
        tab.classList.remove('active');
    });
    event.target.classList.add('active');
    
    renderTransactions(filter);
}

async function deleteTransaction(id, type) {
    if (!confirm('Are you sure you want to delete this transaction?')) return;
    
    try {
        await fetch(`${API_BASE}/${type}/${id}`, { method: 'DELETE' });
        showToast('Transaction deleted!', 'success');
        loadDashboard();
    } catch (error) {
        showToast('Error deleting transaction', 'error');
    }
}

async function addExpense(e) {
    e.preventDefault();
    
    const data = {
        userId: currentUser.id,
        amount: document.getElementById('expenseAmount').value,
        category: document.getElementById('expenseCategory').value,
        description: document.getElementById('expenseDescription').value,
        date: document.getElementById('expenseDate').value
    };
    
    try {
        const response = await fetch(`${API_BASE}/expenses`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(data)
        });
        
        if (response.ok) {
            showToast('Expense added successfully!', 'success');
            e.target.reset();
            document.getElementById('expenseDate').value = new Date().toISOString().split('T')[0];
            loadDashboard();
        }
    } catch (error) {
        showToast('Error adding expense', 'error');
    }
}

async function addIncome(e) {
    e.preventDefault();
    
    const data = {
        userId: currentUser.id,
        amount: document.getElementById('incomeAmount').value,
        source: document.getElementById('incomeSource').value,
        description: document.getElementById('incomeDescription').value,
        date: document.getElementById('incomeDate').value
    };
    
    try {
        const response = await fetch(`${API_BASE}/income`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(data)
        });
        
        if (response.ok) {
            showToast('Income added successfully!', 'success');
            e.target.reset();
            document.getElementById('incomeDate').value = new Date().toISOString().split('T')[0];
            loadDashboard();
        }
    } catch (error) {
        showToast('Error adding income', 'error');
    }
}

async function setBudget(e) {
    e.preventDefault();
    
    const data = {
        userId: currentUser.id,
        category: document.getElementById('budgetCategory').value,
        limit: document.getElementById('budgetLimit').value,
        month: currentMonth,
        year: currentYear
    };
    
    try {
        const response = await fetch(`${API_BASE}/budgets`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(data)
        });
        
        if (response.ok) {
            showToast('Budget set successfully!', 'success');
            e.target.reset();
            loadDashboard();
        }
    } catch (error) {
        showToast('Error setting budget', 'error');
    }
}

async function loadBudgets() {
    try {
        const response = await fetch(`${API_BASE}/budgets?userId=${currentUser.id}&month=${currentMonth}&year=${currentYear}`);
        const budgets = await response.json();
        
        const statsResponse = await fetch(`${API_BASE}/dashboard?userId=${currentUser.id}&month=${currentMonth}&year=${currentYear}`);
        const stats = await statsResponse.json();
        const expenses = stats.expensesByCategory || {};
        
        const list = document.getElementById('budgetList');
        
        if (budgets.length === 0) {
            list.innerHTML = '';
            return;
        }
        
        list.innerHTML = budgets.map(b => {
            const spent = expenses[b.category] || 0;
            const percentage = Math.min((spent / b.limit) * 100, 100);
            const statusClass = percentage >= 100 ? 'danger' : percentage >= 80 ? 'warning' : 'safe';
            
            return `
                <div class="budget-item">
                    <div class="budget-header">
                        <span class="budget-category">${getCategoryEmoji(b.category)} ${b.category}</span>
                        <span class="budget-amount">$${spent.toFixed(2)} / $${b.limit.toFixed(2)}</span>
                    </div>
                    <div class="budget-bar">
                        <div class="budget-progress ${statusClass}" style="width: ${percentage}%"></div>
                    </div>
                    <div class="budget-stats">
                        <span>${percentage.toFixed(0)}% used</span>
                        <span>$${(b.limit - spent).toFixed(2)} remaining</span>
                    </div>
                </div>
            `;
        }).join('');
        
    } catch (error) {
        console.error('Error loading budgets:', error);
    }
}

async function loadCharts() {
    try {
        const response = await fetch(`${API_BASE}/dashboard?userId=${currentUser.id}&month=${currentMonth}&year=${currentYear}`);
        const data = await response.json();
        
        // Expense Pie Chart
        const expenseCtx = document.getElementById('expenseChart').getContext('2d');
        
        if (expenseChart) expenseChart.destroy();
        
        const categories = Object.keys(data.expensesByCategory || {}).filter(k => k !== '_total');
        const amounts = categories.map(c => data.expensesByCategory[c]);
        
        if (categories.length === 0) {
            expenseCtx.canvas.parentElement.innerHTML = `
                <h3><i class="fas fa-chart-pie" style="color: var(--primary);"></i> Expenses by Category</h3>
                <div class="empty-state" style="padding: 20px;">
                    <p>No expense data for this month</p>
                </div>
            `;
        } else {
            expenseChart = new Chart(expenseCtx, {
                type: 'doughnut',
                data: {
                    labels: categories,
                    datasets: [{
                        data: amounts,
                        backgroundColor: [
                            '#ef4444', '#f59e0b', '#10b981', '#3b82f6', 
                            '#8b5cf6', '#ec4899', '#06b6d4', '#84cc16'
                        ],
                        borderWidth: 0
                    }]
                },
                options: {
                    responsive: true,
                    plugins: {
                        legend: {
                            position: 'bottom'
                        }
                    }
                }
            });
        }
        
        // Comparison Bar Chart
        const compCtx = document.getElementById('comparisonChart').getContext('2d');
        
        if (comparisonChart) comparisonChart.destroy();
        
        comparisonChart = new Chart(compCtx, {
            type: 'bar',
            data: {
                labels: ['Income', 'Expenses', 'Balance'],
                datasets: [{
                    data: [data.totalIncome, data.totalExpenses, data.balance],
                    backgroundColor: ['#10b981', '#ef4444', '#6366f1'],
                    borderWidth: 0,
                    borderRadius: 8
                }]
            },
            options: {
                responsive: true,
                plugins: {
                    legend: { display: false }
                },
                scales: {
                    y: { beginAtZero: true }
                }
            }
        });
        
    } catch (error) {
        console.error('Error loading charts:', error);
    }
}

function switchTab(tab) {
    // Update tab buttons
    document.querySelectorAll('.section .tabs .tab').forEach(t => t.classList.remove('active'));
    event.target.classList.add('active');
    
    // Show correct form
    document.querySelectorAll('.tab-content').forEach(f => f.classList.remove('active'));
    document.getElementById(tab + 'Form').classList.add('active');
}

async function exportData() {
    try {
        window.location.href = `${API_BASE}/export?userId=${currentUser.id}`;
        showToast('Export started!', 'success');
    } catch (error) {
        showToast('Error exporting data', 'error');
    }
}

function logout() {
    localStorage.removeItem('user');
    window.location.href = 'index.html';
}

function showToast(message, type = 'success') {
    const container = document.getElementById('toastContainer');
    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.innerHTML = `
        <i class="fas fa-${type === 'success' ? 'check-circle' : type === 'error' ? 'exclamation-circle' : 'exclamation-triangle'}"></i>
        <span>${message}</span>
    `;
    container.appendChild(toast);
    
    setTimeout(() => toast.remove(), 3000);
}

function formatDate(dateStr) {
    const date = new Date(dateStr);
    return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
}

function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text || '';
    return div.innerHTML;
}

function getCategoryEmoji(category) {
    const emojis = {
        'Food': '🍔', 'Transport': '🚗', 'Shopping': '🛒', 'Bills': '📄',
        'Entertainment': '🎬', 'Health': '💊', 'Education': '📚', 'Other': '📦',
        'Salary': '💼', 'Freelance': '💻', 'Business': '🏪', 'Investment': '📈', 'Gift': '🎁'
    };
    return emojis[category] || '📌';
}
