import React, { useState, useEffect } from 'react';
import {
  Plus,
  ArrowDownRight,
  Search,
  Pencil,
  Trash2,
  RotateCcw,
  Wallet
} from 'lucide-react';
import { useOutletContext } from 'react-router-dom';
import api from '../services/api';
import { Transaction, Category, Account } from '../types';
import { formatINR, formatDate } from '../utils/formatters';
import { QuickTransactionModal } from '../components/transactions/QuickTransactionModal';

interface OutletContextType {
  refreshKey?: number;
  triggerRefresh?: () => void;
}

export const ExpensesPage: React.FC = () => {
  const outletContext = useOutletContext<OutletContextType | undefined>();
  const refreshKey = outletContext?.refreshKey ?? 0;
  const triggerRefresh = outletContext?.triggerRefresh;

  const [expenses, setExpenses] = useState<Transaction[]>([]);
  const [totalAmount, setTotalAmount] = useState<number>(0);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(1);
  const [page, setPage] = useState<number>(0);

  const [categories, setCategories] = useState<Category[]>([]);
  const [accounts, setAccounts] = useState<Account[]>([]);

  const [search, setSearch] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [accountId, setAccountId] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingExpense, setEditingExpense] = useState<Transaction | null>(null);

  useEffect(() => {
    fetchFilterOptions();
  }, [refreshKey]);

  useEffect(() => {
    fetchExpenses();
  }, [page, search, categoryId, accountId, startDate, endDate, refreshKey]);

  const fetchFilterOptions = async () => {
    try {
      const [catRes, accRes]: any = await Promise.all([
        api.get('/categories', { params: { type: 'EXPENSE' } }),
        api.get('/accounts')
      ]);
      if (catRes.success) setCategories(catRes.data);
      if (accRes.success) setAccounts(accRes.data);
    } catch (e) {
      // ignore non-fatal filter preload errors
    }
  };

  const fetchExpenses = async () => {
    try {
      setLoading(true);
      setError(null);
      const baseParams: any = {
        type: 'EXPENSE'
      };
      if (search.trim()) baseParams.search = search.trim();
      if (categoryId) baseParams.categoryId = categoryId;
      if (accountId) baseParams.accountId = accountId;
      if (startDate) baseParams.startDate = startDate;
      if (endDate) baseParams.endDate = endDate;

      const [listRes, summaryRes]: any = await Promise.all([
        api.get('/transactions', {
          params: { ...baseParams, page, size: 15, sortBy: 'transactionDate', sortDir: 'DESC' }
        }),
        api.get('/transactions/summary', { params: baseParams })
      ]);

      if (listRes.success) {
        setExpenses(listRes.data.content);
        setTotalPages(listRes.data.totalPages || 1);
        setTotalElements(listRes.data.totalElements ?? listRes.data.content.length);
      }
      if (summaryRes.success) {
        setTotalAmount(Number(summaryRes.data.totalAmount || 0));
      }
    } catch (e: any) {
      setError(e?.message || 'Failed to load expenses');
    } finally {
      setLoading(false);
    }
  };

  const handleOpenAdd = () => {
    setEditingExpense(null);
    setModalOpen(true);
  };

  const handleOpenEdit = (expense: Transaction) => {
    setEditingExpense(expense);
    setModalOpen(true);
  };

  const handleDelete = async (expense: Transaction) => {
    if (!window.confirm(`Delete expense "${expense.title}" (${formatINR(expense.amount)})? Account balance and budgets will be updated.`)) {
      return;
    }
    try {
      await api.delete(`/transactions/${expense.id}`);
      await fetchExpenses();
      await fetchFilterOptions();
      triggerRefresh?.();
    } catch (e: any) {
      alert(e?.message || 'Failed to delete expense');
    }
  };

  const handleModalSuccess = () => {
    fetchExpenses();
    fetchFilterOptions();
    triggerRefresh?.();
  };

  const handleResetFilters = () => {
    setSearch('');
    setCategoryId('');
    setAccountId('');
    setStartDate('');
    setEndDate('');
    setPage(0);
  };

  const hasFilters = Boolean(search || categoryId || accountId || startDate || endDate);
  const averageExpense = totalElements > 0 ? totalAmount / totalElements : 0;
  const totalAvailableBalance = accounts.reduce((sum, acc) => sum + Number(acc.balance || 0), 0);

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            Expense Management
          </h1>
          <p className="text-sm text-slate-500">
            Monitor everyday outlays, category expenditures, and account deductions.
          </p>
        </div>
        <button
          onClick={handleOpenAdd}
          className="flex items-center gap-2 px-4 py-2 bg-rose-600 hover:bg-rose-700 text-white rounded-xl text-xs font-semibold shadow-sm"
        >
          <Plus className="w-4 h-4" /> Add Expense
        </button>
      </div>

      {/* Summary Banner */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <div className="lg:col-span-2 bg-gradient-to-r from-rose-600 to-red-700 rounded-2xl p-6 text-white shadow-md flex flex-col justify-between">
          <div>
            <span className="text-xs uppercase tracking-wider font-semibold opacity-80">
              {hasFilters ? 'Filtered Tracked Expenses' : 'Total Tracked Expenses'}
            </span>
            <div className="text-3xl font-extrabold mt-1">{formatINR(totalAmount)}</div>
          </div>
          <div className="flex flex-wrap items-center gap-4 text-xs opacity-90 mt-3">
            <span>{totalElements} logged expense {totalElements === 1 ? 'item' : 'items'}</span>
            <span>•</span>
            <span>Average: {formatINR(averageExpense)}</span>
          </div>
        </div>

        <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl p-5 shadow-xs flex flex-col justify-between">
          <div className="flex items-center justify-between text-slate-500 mb-2">
            <span className="text-xs font-semibold uppercase tracking-wider">Available Across Accounts</span>
            <Wallet className="w-4 h-4 text-brand-600" />
          </div>
          <div className="text-xl font-bold text-slate-900 dark:text-white">
            {formatINR(totalAvailableBalance)}
          </div>
          <div className="mt-2 space-y-1">
            {accounts.slice(0, 3).map((acc) => (
              <div key={acc.id} className="flex items-center justify-between text-xs text-slate-500">
                <span className="truncate">{acc.name}</span>
                <span className="font-semibold text-slate-700 dark:text-slate-300">{formatINR(acc.balance)}</span>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* Filters */}
      <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl p-4 shadow-xs flex flex-col lg:flex-row gap-3 items-stretch lg:items-center justify-between">
        <div className="relative flex-1 min-w-[200px]">
          <Search className="w-4 h-4 absolute left-3 top-2.5 text-slate-400" />
          <input
            type="text"
            placeholder="Search expenses by title or notes..."
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            className="w-full pl-9 pr-4 py-2 bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-xl text-xs focus:outline-none focus:ring-2 focus:ring-brand-500 text-slate-900 dark:text-white"
          />
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <select
            value={categoryId}
            onChange={(e) => {
              setCategoryId(e.target.value);
              setPage(0);
            }}
            className="px-3 py-2 bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-xl text-xs font-medium text-slate-700 dark:text-slate-200 focus:outline-none"
          >
            <option value="">All Categories</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>

          <select
            value={accountId}
            onChange={(e) => {
              setAccountId(e.target.value);
              setPage(0);
            }}
            className="px-3 py-2 bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-xl text-xs font-medium text-slate-700 dark:text-slate-200 focus:outline-none"
          >
            <option value="">All Accounts</option>
            {accounts.map((a) => (
              <option key={a.id} value={a.id}>
                {a.name}
              </option>
            ))}
          </select>

          <input
            type="date"
            value={startDate}
            onChange={(e) => {
              setStartDate(e.target.value);
              setPage(0);
            }}
            title="Start Date"
            className="px-3 py-2 bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-xl text-xs text-slate-700 dark:text-slate-200 focus:outline-none"
          />
          <input
            type="date"
            value={endDate}
            onChange={(e) => {
              setEndDate(e.target.value);
              setPage(0);
            }}
            title="End Date"
            className="px-3 py-2 bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-xl text-xs text-slate-700 dark:text-slate-200 focus:outline-none"
          />

          {hasFilters && (
            <button
              onClick={handleResetFilters}
              className="flex items-center gap-1 px-3 py-2 text-xs font-semibold text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 rounded-xl"
            >
              <RotateCcw className="w-3.5 h-3.5" /> Reset
            </button>
          )}
        </div>
      </div>

      {error && (
        <div className="p-3 bg-red-50 dark:bg-red-950/40 text-red-600 dark:text-red-400 rounded-xl text-xs font-medium">
          {error}
        </div>
      )}

      {/* Expense History */}
      <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl overflow-hidden shadow-xs">
        <div className="p-4 border-b border-slate-100 dark:border-slate-800 font-bold text-sm text-slate-800 dark:text-slate-100 flex items-center justify-between">
          <span>Expense History</span>
          <span className="text-xs font-medium text-slate-400">{totalElements} records</span>
        </div>
        <div className="divide-y divide-slate-100 dark:divide-slate-800">
          {loading ? (
            <div className="p-8 text-center text-xs text-slate-400">Loading expenses...</div>
          ) : expenses.length > 0 ? (
            expenses.map((exp) => (
              <div key={exp.id} className="p-4 flex items-center justify-between gap-4 hover:bg-slate-50/50 dark:hover:bg-slate-800/20">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-9 h-9 rounded-xl bg-rose-50 dark:bg-rose-950/40 text-rose-600 flex items-center justify-center font-bold shrink-0">
                    <ArrowDownRight className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <p className="text-sm font-semibold text-slate-900 dark:text-white truncate">{exp.title}</p>
                    <p className="text-xs text-slate-400 truncate">
                      {exp.categoryName} • Paid from {exp.accountName} • {exp.paymentMethod}
                    </p>
                    {exp.notes && <p className="text-[11px] text-slate-400 mt-0.5 truncate">{exp.notes}</p>}
                  </div>
                </div>
                <div className="flex items-center gap-4 shrink-0">
                  <div className="text-right">
                    <p className="text-sm font-bold text-rose-600 dark:text-rose-400">-{formatINR(exp.amount)}</p>
                    <p className="text-xs text-slate-400">{formatDate(exp.transactionDate)}</p>
                  </div>
                  <div className="flex items-center gap-1">
                    <button
                      onClick={() => handleOpenEdit(exp)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-brand-600 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
                      title="Edit Expense"
                    >
                      <Pencil className="w-4 h-4" />
                    </button>
                    <button
                      onClick={() => handleDelete(exp)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-red-500 hover:bg-red-50 dark:hover:bg-red-950/30 transition-colors"
                      title="Delete Expense"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              </div>
            ))
          ) : (
            <div className="p-8 text-center text-xs text-slate-400">
              {hasFilters ? 'No expenses match your filters' : 'No expense records found'}
            </div>
          )}
        </div>

        {totalPages > 1 && (
          <div className="px-6 py-4 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between text-xs text-slate-500">
            <span>
              Page {page + 1} of {totalPages}
            </span>
            <div className="flex items-center gap-2">
              <button
                disabled={page === 0}
                onClick={() => setPage((p) => p - 1)}
                className="px-3 py-1.5 rounded-lg border border-slate-200 dark:border-slate-700 disabled:opacity-40"
              >
                Previous
              </button>
              <button
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="px-3 py-1.5 rounded-lg border border-slate-200 dark:border-slate-700 disabled:opacity-40"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      <QuickTransactionModal
        isOpen={modalOpen}
        onClose={() => {
          setModalOpen(false);
          setEditingExpense(null);
        }}
        onSuccess={handleModalSuccess}
        defaultType="EXPENSE"
        initialTransaction={editingExpense}
      />
    </div>
  );
};
