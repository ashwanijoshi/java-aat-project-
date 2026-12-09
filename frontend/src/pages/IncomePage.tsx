import React, { useState, useEffect } from 'react';
import { Plus, ArrowUpRight, Pencil, Trash2 } from 'lucide-react';
import { useOutletContext } from 'react-router-dom';
import api from '../services/api';
import { Transaction } from '../types';
import { formatINR, formatDate } from '../utils/formatters';
import { QuickTransactionModal } from '../components/transactions/QuickTransactionModal';

interface OutletContextType {
  refreshKey?: number;
  triggerRefresh?: () => void;
}

export const IncomePage: React.FC = () => {
  const outletContext = useOutletContext<OutletContextType | undefined>();
  const refreshKey = outletContext?.refreshKey ?? 0;
  const triggerRefresh = outletContext?.triggerRefresh;

  const [incomes, setIncomes] = useState<Transaction[]>([]);
  const [totalIncome, setTotalIncome] = useState<number>(0);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(1);
  const [page, setPage] = useState<number>(0);
  const [loading, setLoading] = useState(true);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingIncome, setEditingIncome] = useState<Transaction | null>(null);

  useEffect(() => {
    fetchIncomes();
  }, [page, refreshKey]);

  const fetchIncomes = async () => {
    try {
      setLoading(true);
      const [listRes, summaryRes]: any = await Promise.all([
        api.get('/transactions', {
          params: { type: 'INCOME', page, size: 15, sortBy: 'transactionDate', sortDir: 'DESC' }
        }),
        api.get('/transactions/summary', { params: { type: 'INCOME' } })
      ]);
      if (listRes.success) {
        setIncomes(listRes.data.content);
        setTotalPages(listRes.data.totalPages || 1);
        setTotalElements(listRes.data.totalElements ?? listRes.data.content.length);
      }
      if (summaryRes.success) {
        setTotalIncome(Number(summaryRes.data.totalAmount || 0));
      }
    } catch (e) {
      console.error(e);
    } finally {
      setLoading(false);
    }
  };

  const handleDelete = async (inc: Transaction) => {
    if (!window.confirm(`Delete income "${inc.title}" (${formatINR(inc.amount)})? Account balance will be updated.`)) {
      return;
    }
    try {
      await api.delete(`/transactions/${inc.id}`);
      await fetchIncomes();
      triggerRefresh?.();
    } catch (e: any) {
      alert(e?.message || 'Failed to delete income');
    }
  };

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
          onClick={() => {
            setEditingIncome(null);
            setModalOpen(true);
          }}
          className="flex items-center gap-2 px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white rounded-xl text-xs font-semibold shadow-sm"
        >
          <Plus className="w-4 h-4" /> Add Income
        </button>
      </div>

      {/* Top Metric */}
      <div className="bg-gradient-to-r from-emerald-600 to-teal-700 rounded-2xl p-6 text-white shadow-md">
        <span className="text-xs uppercase tracking-wider font-semibold opacity-80">Total Tracked Income</span>
        <div className="text-3xl font-extrabold mt-1">{formatINR(totalIncome)}</div>
        <p className="text-xs opacity-90 mt-2">{totalElements} logged income deposits</p>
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
              <div key={inc.id} className="p-4 flex items-center justify-between gap-4 hover:bg-slate-50/50 dark:hover:bg-slate-800/20">
                <div className="flex items-center gap-3">
                  <div className="w-9 h-9 rounded-xl bg-emerald-50 dark:bg-emerald-950/40 text-emerald-600 flex items-center justify-center font-bold">
                    <ArrowUpRight className="w-5 h-5" />
                  </div>
                  <div>
                    <p className="text-sm font-semibold text-slate-900 dark:text-white">{inc.title}</p>
                    <p className="text-xs text-slate-400">{inc.categoryName} • Deposited into {inc.accountName}</p>
                  </div>
                </div>
                <div className="flex items-center gap-4">
                  <div className="text-right">
                    <p className="text-sm font-bold text-emerald-600 dark:text-emerald-400">+{formatINR(inc.amount)}</p>
                    <p className="text-xs text-slate-400">{formatDate(inc.transactionDate)}</p>
                  </div>
                  <div className="flex items-center gap-1">
                    <button
                      onClick={() => {
                        setEditingIncome(inc);
                        setModalOpen(true);
                      }}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-brand-600 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
                      title="Edit Income"
                    >
                      <Pencil className="w-4 h-4" />
                    </button>
                    <button
                      onClick={() => handleDelete(inc)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-red-500 hover:bg-red-50 dark:hover:bg-red-950/30 transition-colors"
                      title="Delete Income"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              </div>
            ))
          ) : (
            <div className="p-8 text-center text-xs text-slate-400">No income transactions found</div>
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
          setEditingIncome(null);
        }}
        onSuccess={() => {
          fetchIncomes();
          triggerRefresh?.();
        }}
        defaultType="INCOME"
        initialTransaction={editingIncome}
      />
    </div>
  );
};
