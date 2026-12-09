export interface User {
  id: number;
  fullName: string;
  email: string;
  currency: string;
  theme: string;
  avatarUrl?: string;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  id: number;
  fullName: string;
  email: string;
  currency: string;
  theme: string;
  avatarUrl?: string;
}

export interface Account {
  id: number;
  name: string;
  type: 'BANK' | 'CASH' | 'UPI' | 'CREDIT_CARD' | 'WALLET' | 'INVESTMENT';
  balance: number;
  currency: string;
  accountNumber?: string;
  color?: string;
  active: boolean;
}

export interface Category {
  id: number;
  name: string;
  type: 'INCOME' | 'EXPENSE';
  icon: string;
  color: string;
  isDefault: boolean;
}

export interface Transaction {
  id: number;
  accountId: number;
  accountName: string;
  toAccountId?: number;
  toAccountName?: string;
  categoryId?: number;
  categoryName?: string;
  categoryIcon?: string;
  categoryColor?: string;
  type: 'INCOME' | 'EXPENSE' | 'TRANSFER';
  amount: number;
  transactionDate: string;
  title: string;
  description?: string;
  paymentMethod: 'CASH' | 'CARD' | 'UPI' | 'NET_BANKING' | 'CHEQUE' | 'ONLINE' | 'OTHER';
  receiptUrl?: string;
  notes?: string;
  createdAt: string;
}

export interface Budget {
  id: number;
  categoryId?: number;
  categoryName: string;
  categoryColor: string;
  categoryIcon: string;
  name: string;
  amount: number;
  spent: number;
  remaining: number;
  percentageSpent: number;
  period: 'MONTHLY' | 'YEARLY' | 'CUSTOM';
  startDate: string;
  endDate: string;
  status: 'NORMAL' | 'WARNING_75' | 'WARNING_90' | 'EXCEEDED';
}

export interface SavingsGoal {
  id: number;
  name: string;
  targetAmount: number;
  currentAmount: number;
  remainingAmount: number;
  progressPercentage: number;
  targetDate: string;
  description?: string;
  status: 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
  color: string;
}

export interface RecurringTransaction {
  id: number;
  accountId: number;
  accountName: string;
  categoryId?: number;
  categoryName?: string;
  type: 'INCOME' | 'EXPENSE' | 'TRANSFER';
  amount: number;
  title: string;
  frequency: 'DAILY' | 'WEEKLY' | 'MONTHLY' | 'YEARLY';
  startDate: string;
  endDate?: string;
  nextExecutionDate: string;
  lastExecutionDate?: string;
  active: boolean;
}

export interface AppNotification {
  id: number;
  title: string;
  message: string;
  type: 'BUDGET_WARNING' | 'BUDGET_EXCEEDED' | 'GOAL_REACHED' | 'RECURRING_PAYMENT' | 'UNUSUAL_SPENDING' | 'SYSTEM';
  read: boolean;
  actionUrl?: string;
  createdAt: string;
}

export interface DashboardSummary {
  totalBalance: number;
  currentMonthIncome: number;
  currentMonthExpense: number;
  currentMonthSavings: number;
  savingsRate: number;
  prevMonthIncome: number;
  prevMonthExpense: number;
  incomeGrowthPercentage: number;
  expenseGrowthPercentage: number;
  monthlyBudgetLimit: number;
  monthlyBudgetSpent: number;
  monthlyBudgetUsagePercentage: number;
  recentTransactions: Transaction[];
  upcomingRecurring: RecurringTransaction[];
  topSpendingCategories: {
    categoryId: number;
    categoryName: string;
    color: string;
    amount: number;
    percentage: number;
  }[];
  monthlyExpenseTrend: {
    month: string;
    income: number;
    expense: number;
    savings: number;
  }[];
  activeBudgets: Budget[];
  smartInsights: string[];
}
