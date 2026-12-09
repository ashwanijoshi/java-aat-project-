import React, { useState, useEffect } from 'react';
import { Plus, TrendingDown, ArrowDownRight } from 'lucide-react';
import api from '../services/api';
import { Transaction } from '../types';
import { formatINR, formatDate } from '../utils/formatters';
import { QuickTransactionModal } from '../components/transactions/QuickTransactionModal';

export const ExpensesPage: React.FC = () => {
  const [expenses, setExpenses] = useState<Transaction[]>([]);
  const [loading, setLoading] = useState(true);
  const [modalOpen, setModalOpen] = useState(false);

  useEffect(() => {
    fetchExpenses();
  }, []);

  const fetchExpenses = async () => {
    try {
      setLoading(true);
      const res: any = await api.get('/transactions', {
        params: { type: 'EXPENSE', size: 50, sortBy: 'transactionDate', sortDir: 'DESC' }
      });
      if (res.success) {
        setExpenses(res.data.content);
      }
    } catch (e) {
      console.error(e);
    } finally {
      setLoading(false);
    }
  };

  const totalExpense = expenses.reduce((sum, item) => sum + item.amount, 0);

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            Expense Management
          </h1>
          <p className="text-sm text-slate-500">
            Monitor everyday outlays, recurring bills, and category expenditures.
          </p>
        </div>
        <button
          onClick={() => setModalOpen(true)}
          className="flex items-center gap-2 px-4 py-2 bg-rose-600 hover:bg-rose-700 text-white rounded-xl text-xs font-semibold shadow-sm"
        >
          <Plus className="w-4 h-4" /> Add Expense
        </button>
      </div>

      <div className="bg-gradient-to-r from-rose-600 to-red-700 rounded-2xl p-6 text-white shadow-md">
        <span className="text-xs uppercase tracking-wider font-semibold opacity-80">Total Tracked Expenses</span>
        <div className="text-3xl font-extrabold mt-1">{formatINR(totalExpense)}</div>
        <p className="text-xs opacity-90 mt-2">{expenses.length} logged expense items</p>
      </div>

      <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl overflow-hidden shadow-xs">
        <div className="p-4 border-b border-slate-100 dark:border-slate-800 font-bold text-sm text-slate-800 dark:text-slate-100">
          Expense History
        </div>
        <div className="divide-y divide-slate-100 dark:divide-slate-800">
          {loading ? (
            <div className="p-8 text-center text-xs text-slate-400">Loading expenses...</div>
          ) : expenses.length > 0 ? (
            expenses.map((exp) => (
              <div key={exp.id} className="p-4 flex items-center justify-between hover:bg-slate-50/50 dark:hover:bg-slate-800/20">
                <div className="flex items-center gap-3">
                  <div className="w-9 h-9 rounded-xl bg-rose-50 dark:bg-rose-950/40 text-rose-600 flex items-center justify-center font-bold">
                    <ArrowDownRight className="w-5 h-5" />
                  </div>
                  <div>
                    <p className="text-sm font-semibold text-slate-900 dark:text-white">{exp.title}</p>
                    <p className="text-xs text-slate-400">{exp.categoryName} • Paid from {exp.accountName}</p>
                  </div>
                </div>
                <div className="text-right">
                  <p className="text-sm font-bold text-slate-900 dark:text-white">-{formatINR(exp.amount)}</p>
                  <p className="text-xs text-slate-400">{formatDate(exp.transactionDate)}</p>
                </div>
              </div>
            ))
          ) : (
            <div className="p-8 text-center text-xs text-slate-400">No expense records found</div>
          )}
        </div>
      </div>

      <QuickTransactionModal
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        onSuccess={fetchExpenses}
        defaultType="EXPENSE"
      />
    </div>
  );
};
