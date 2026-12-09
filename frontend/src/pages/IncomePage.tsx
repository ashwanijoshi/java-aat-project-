import React, { useState, useEffect } from 'react';
import { Plus, TrendingUp, Calendar, ArrowUpRight } from 'lucide-react';
import api from '../services/api';
import { Transaction } from '../types';
import { formatINR, formatDate } from '../utils/formatters';
import { QuickTransactionModal } from '../components/transactions/QuickTransactionModal';

export const IncomePage: React.FC = () => {
  const [incomes, setIncomes] = useState<Transaction[]>([]);
  const [loading, setLoading] = useState(true);
  const [modalOpen, setModalOpen] = useState(false);

  useEffect(() => {
    fetchIncomes();
  }, []);

  const fetchIncomes = async () => {
    try {
      setLoading(true);
      const res: any = await api.get('/transactions', {
        params: { type: 'INCOME', size: 50, sortBy: 'transactionDate', sortDir: 'DESC' }
      });
      if (res.success) {
        setIncomes(res.data.content);
      }
    } catch (e) {
      console.error(e);
    } finally {
      setLoading(false);
    }
  };

  const totalIncome = incomes.reduce((sum, item) => sum + item.amount, 0);

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            Income Streams
          </h1>
          <p className="text-sm text-slate-500">
            Track salaries, investments, client payouts and side ventures.
          </p>
        </div>
        <button
          onClick={() => setModalOpen(true)}
          className="flex items-center gap-2 px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white rounded-xl text-xs font-semibold shadow-sm"
        >
          <Plus className="w-4 h-4" /> Add Income
        </button>
      </div>

      {/* Top Metric */}
      <div className="bg-gradient-to-r from-emerald-600 to-teal-700 rounded-2xl p-6 text-white shadow-md">
        <span className="text-xs uppercase tracking-wider font-semibold opacity-80">Total Tracked Income</span>
        <div className="text-3xl font-extrabold mt-1">{formatINR(totalIncome)}</div>
        <p className="text-xs opacity-90 mt-2">{incomes.length} logged income deposits</p>
      </div>

      {/* Table */}
      <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl overflow-hidden shadow-xs">
        <div className="p-4 border-b border-slate-100 dark:border-slate-800 font-bold text-sm text-slate-800 dark:text-slate-100">
          Income History
        </div>
        <div className="divide-y divide-slate-100 dark:divide-slate-800">
          {loading ? (
            <div className="p-8 text-center text-xs text-slate-400">Loading income logs...</div>
          ) : incomes.length > 0 ? (
            incomes.map((inc) => (
              <div key={inc.id} className="p-4 flex items-center justify-between hover:bg-slate-50/50 dark:hover:bg-slate-800/20">
                <div className="flex items-center gap-3">
                  <div className="w-9 h-9 rounded-xl bg-emerald-50 dark:bg-emerald-950/40 text-emerald-600 flex items-center justify-center font-bold">
                    <ArrowUpRight className="w-5 h-5" />
                  </div>
                  <div>
                    <p className="text-sm font-semibold text-slate-900 dark:text-white">{inc.title}</p>
                    <p className="text-xs text-slate-400">{inc.categoryName} • Deposited into {inc.accountName}</p>
                  </div>
                </div>
                <div className="text-right">
                  <p className="text-sm font-bold text-emerald-600 dark:text-emerald-400">+{formatINR(inc.amount)}</p>
                  <p className="text-xs text-slate-400">{formatDate(inc.transactionDate)}</p>
                </div>
              </div>
            ))
          ) : (
            <div className="p-8 text-center text-xs text-slate-400">No income transactions found</div>
          )}
        </div>
      </div>

      <QuickTransactionModal
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        onSuccess={fetchIncomes}
        defaultType="INCOME"
      />
    </div>
  );
};
