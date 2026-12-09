import React, { useState, useEffect } from 'react';
import { Plus, PieChart, AlertTriangle, CheckCircle, Trash2 } from 'lucide-react';
import { useOutletContext } from 'react-router-dom';
import api from '../services/api';
import { Budget, Category } from '../types';
import { formatINR, formatDate } from '../utils/formatters';

export const BudgetsPage: React.FC = () => {
  const outletContext = useOutletContext<{ refreshKey?: number } | undefined>();
  const refreshKey = outletContext?.refreshKey ?? 0;

  const [budgets, setBudgets] = useState<Budget[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [loading, setLoading] = useState(true);
  const [isModalOpen, setIsModalOpen] = useState(false);

  // Form states
  const [name, setName] = useState('');
  const [amount, setAmount] = useState('');
  const [categoryId, setCategoryId] = useState<string>('');
  const [startDate, setStartDate] = useState(() => {
    const now = new Date();
    const y = now.getFullYear();
    const m = String(now.getMonth() + 1).padStart(2, '0');
    return `${y}-${m}-01`;
  });
  const [endDate, setEndDate] = useState(() => {
    const now = new Date();
    const lastDay = new Date(now.getFullYear(), now.getMonth() + 1, 0);
    const y = lastDay.getFullYear();
    const m = String(lastDay.getMonth() + 1).padStart(2, '0');
    const d = String(lastDay.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
  });

  useEffect(() => {
    fetchBudgets();
    fetchCategories();
  }, [refreshKey]);

  const fetchBudgets = async () => {
    try {
      setLoading(true);
      const res: any = await api.get('/budgets');
      if (res.success) setBudgets(res.data);
    } catch (e) {
      console.error(e);
    } finally {
      setLoading(false);
    }
  };

  const fetchCategories = async () => {
    try {
      const res: any = await api.get('/categories?type=EXPENSE');
      if (res.success) setCategories(res.data);
    } catch (e) {}
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.post('/budgets', {
        name,
        amount: parseFloat(amount),
        categoryId: categoryId ? Number(categoryId) : null,
        period: 'MONTHLY',
        startDate,
        endDate
      });
      setIsModalOpen(false);
      setName('');
      setAmount('');
      fetchBudgets();
    } catch (err: any) {
      alert(err?.message || 'Failed creating budget');
    }
  };

  const handleDelete = async (id: number) => {
    if (!window.confirm('Delete this budget target?')) return;
    try {
      await api.delete(`/budgets/${id}`);
      fetchBudgets();
    } catch (e: any) {
      alert(e?.message || 'Failed to delete budget');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            Budget Management
          </h1>
          <p className="text-sm text-slate-500">
            Set spending limits with automated 75%, 90% and 100% threshold alerts.
          </p>
        </div>
        <button
          onClick={() => setIsModalOpen(true)}
          className="flex items-center gap-2 px-4 py-2 bg-brand-600 hover:bg-brand-700 text-white rounded-xl text-xs font-semibold shadow-sm"
        >
          <Plus className="w-4 h-4" /> Create Budget
        </button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
        {budgets.map((b) => {
          const isOver = b.status === 'EXCEEDED';
          const is90 = b.status === 'WARNING_90';
          const is75 = b.status === 'WARNING_75';

          return (
            <div
              key={b.id}
              className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl p-6 shadow-xs flex flex-col justify-between"
            >
              <div>
                <div className="flex items-start justify-between gap-2 mb-3">
                  <div>
                    <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                      {b.categoryName}
                    </span>
                    <h3 className="text-lg font-bold text-slate-900 dark:text-white mt-0.5">{b.name}</h3>
                  </div>
                  <button
                    onClick={() => handleDelete(b.id)}
                    className="p-1.5 text-slate-400 hover:text-red-500 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>

                <div className="flex items-baseline justify-between mb-2">
                  <div className="text-2xl font-extrabold text-slate-900 dark:text-white">
                    {formatINR(b.spent)}
                  </div>
                  <div className="text-xs text-slate-500 font-medium">
                    Limit: {formatINR(b.amount)}
                  </div>
                </div>

                {/* Progress bar */}
                <div className="w-full h-2.5 bg-slate-100 dark:bg-slate-800 rounded-full overflow-hidden mb-3">
                  <div
                    className={`h-full rounded-full transition-all duration-300 ${
                      isOver ? 'bg-red-500' : is90 ? 'bg-amber-500' : is75 ? 'bg-yellow-400' : 'bg-brand-600'
                    }`}
                    style={{ width: `${Math.min(b.percentageSpent, 100)}%` }}
                  />
                </div>

                <div className="flex items-center justify-between text-xs">
                  <span className="font-semibold text-slate-600 dark:text-slate-400">
                    {b.percentageSpent.toFixed(1)}% spent
                  </span>
                  <span
                    className={`font-semibold ${
                      b.remaining < 0 ? 'text-red-500' : 'text-emerald-600 dark:text-emerald-400'
                    }`}
                  >
                    {b.remaining < 0
                      ? `Exceeded by ${formatINR(Math.abs(b.remaining))}`
                      : `${formatINR(b.remaining)} remaining`}
                  </span>
                </div>
              </div>

              <div className="mt-4 pt-3 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between text-[11px] text-slate-400">
                <span>Period: {formatDate(b.startDate)} - {formatDate(b.endDate)}</span>
                {isOver && (
                  <span className="flex items-center gap-1 text-red-500 font-semibold">
                    <AlertTriangle className="w-3.5 h-3.5" /> Exceeded
                  </span>
                )}
              </div>
            </div>
          );
        })}

        {budgets.length === 0 && !loading && (
          <div className="col-span-full py-16 text-center bg-white dark:bg-navy-900 rounded-2xl border border-slate-200 dark:border-slate-800 text-slate-400 text-sm">
            No budgets configured yet. Create one to keep your expenses on target!
          </div>
        )}
      </div>

      {/* Modal */}
      {isModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs">
          <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl w-full max-w-md p-6 shadow-2xl">
            <h3 className="text-lg font-bold text-slate-900 dark:text-white mb-4">Set New Budget</h3>
            <form onSubmit={handleCreate} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-slate-500 mb-1">Budget Name *</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Monthly Groceries or Overall Limit"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-500 mb-1">Limit Amount (₹) *</label>
                <input
                  type="number"
                  step="0.01"
                  required
                  placeholder="20000"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white font-bold"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-500 mb-1">
                  Category (Leave blank for Total Monthly Budget)
                </label>
                <select
                  value={categoryId}
                  onChange={(e) => setCategoryId(e.target.value)}
                  className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                >
                  <option value="">Overall Total Budget (All Categories)</option>
                  {categories.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-500 mb-1">Start Date</label>
                  <input
                    type="date"
                    required
                    value={startDate}
                    onChange={(e) => setStartDate(e.target.value)}
                    className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-500 mb-1">End Date</label>
                  <input
                    type="date"
                    required
                    value={endDate}
                    onChange={(e) => setEndDate(e.target.value)}
                    className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                  />
                </div>
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setIsModalOpen(false)}
                  className="px-4 py-2 text-xs font-semibold rounded-xl text-slate-500"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 text-xs font-semibold bg-brand-600 hover:bg-brand-700 text-white rounded-xl shadow-sm"
                >
                  Create
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
