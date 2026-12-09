import React, { useState, useEffect } from 'react';
import { Download, Calendar, BarChart2, TrendingUp, TrendingDown, Lightbulb } from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  PieChart,
  Pie,
  Cell
} from 'recharts';
import api from '../services/api';
import { formatINR, downloadTransactionsCsv, getTodayDateInputValue } from '../utils/formatters';
import { useOutletContext } from 'react-router-dom';

export const AnalyticsPage: React.FC = () => {
  const outletContext = useOutletContext<{ refreshKey?: number } | undefined>();
  const refreshKey = outletContext?.refreshKey ?? 0;

  const [report, setReport] = useState<any>(null);
  const [loading, setLoading] = useState(true);
  const [startDate, setStartDate] = useState(() => {
    const now = new Date();
    return `${now.getFullYear()}-01-01`;
  });
  const [endDate, setEndDate] = useState(getTodayDateInputValue());

  useEffect(() => {
    fetchReport();
  }, [startDate, endDate, refreshKey]);

  const fetchReport = async () => {
    try {
      setLoading(true);
      const res: any = await api.get('/analytics/report', {
        params: { startDate, endDate }
      });
      if (res.success) {
        setReport(res.data);
      }
    } catch (e) {
      console.error(e);
    } finally {
      setLoading(false);
    }
  };

  const handleExportCsv = async () => {
    try {
      await downloadTransactionsCsv({ startDate, endDate });
    } catch (e: any) {
      alert(e?.message || 'Failed to export CSV');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            Analytics & Reports
          </h1>
          <p className="text-sm text-slate-500">
            Deep financial breakdown, category analysis and CSV statement exports.
          </p>
        </div>

        <div className="flex items-center gap-3">
          <div className="flex items-center gap-2 bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-xl px-3 py-1.5 text-xs text-slate-700 dark:text-slate-300">
            <Calendar className="w-3.5 h-3.5 text-slate-400" />
            <input
              type="date"
              value={startDate}
              onChange={(e) => setStartDate(e.target.value)}
              className="bg-transparent focus:outline-none"
            />
            <span className="text-slate-400">to</span>
            <input
              type="date"
              value={endDate}
              onChange={(e) => setEndDate(e.target.value)}
              className="bg-transparent focus:outline-none"
            />
          </div>

          <button
            onClick={handleExportCsv}
            className="flex items-center gap-2 px-3.5 py-2 bg-brand-600 hover:bg-brand-700 text-white rounded-xl text-xs font-semibold shadow-sm"
          >
            <Download className="w-4 h-4" /> Export CSV
          </button>
        </div>
      </div>

      {report && (
        <>
          {/* Insights */}
          {report.ruleBasedInsights && report.ruleBasedInsights.length > 0 && (
            <div className="bg-gradient-to-r from-brand-900 to-indigo-950 border border-brand-800/40 rounded-2xl p-4.5 text-white flex items-start gap-3">
              <Lightbulb className="w-5 h-5 text-amber-300 shrink-0 mt-0.5" />
              <div className="text-sm space-y-1">
                {report.ruleBasedInsights.map((ins: string, i: number) => (
                  <p key={i} className="text-slate-200">{ins}</p>
                ))}
              </div>
            </div>
          )}

          {/* Metric cards */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl p-5 shadow-xs">
              <span className="text-xs uppercase font-semibold text-slate-400">Total Income</span>
              <div className="text-2xl font-bold text-emerald-600 mt-1">{formatINR(report.totalIncome)}</div>
            </div>

            <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl p-5 shadow-xs">
              <span className="text-xs uppercase font-semibold text-slate-400">Total Expenses</span>
              <div className="text-2xl font-bold text-rose-600 mt-1">{formatINR(report.totalExpense)}</div>
            </div>

            <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl p-5 shadow-xs">
              <span className="text-xs uppercase font-semibold text-slate-400">Net Surplus / Savings</span>
              <div className="text-2xl font-bold text-slate-900 dark:text-white mt-1">{formatINR(report.netSavings)}</div>
              <p className="text-xs text-slate-400 mt-1">Savings Rate: {report.savingsRate?.toFixed(1)}%</p>
            </div>

            <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl p-5 shadow-xs">
              <span className="text-xs uppercase font-semibold text-slate-400">Average Daily Burn</span>
              <div className="text-2xl font-bold text-slate-900 dark:text-white mt-1">{formatINR(report.averageDailyExpense)}</div>
            </div>
          </div>

          {/* Breakdown Charts */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl p-6 shadow-xs">
              <h3 className="text-base font-bold text-slate-900 dark:text-white mb-1">Expense by Category</h3>
              <p className="text-xs text-slate-500 mb-6">Distribution of outflows for selected range</p>
              <div className="h-64 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={report.categoryExpenses} layout="vertical" margin={{ left: 30, right: 30 }}>
                    <XAxis type="number" stroke="#94A3B8" fontSize={11} tickFormatter={(v) => `₹${v}`} />
                    <YAxis dataKey="categoryName" type="category" stroke="#94A3B8" fontSize={11} width={80} />
                    <Tooltip formatter={(val: any) => formatINR(val)} />
                    <Bar dataKey="amount" fill="#6366F1" radius={[0, 6, 6, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>

            <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl p-6 shadow-xs">
              <h3 className="text-base font-bold text-slate-900 dark:text-white mb-1">Income Sources</h3>
              <p className="text-xs text-slate-500 mb-6">Distribution of inflows for selected range</p>
              <div className="h-64 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={report.categoryIncomes} layout="vertical" margin={{ left: 30, right: 30 }}>
                    <XAxis type="number" stroke="#94A3B8" fontSize={11} tickFormatter={(v) => `₹${v}`} />
                    <YAxis dataKey="categoryName" type="category" stroke="#94A3B8" fontSize={11} width={80} />
                    <Tooltip formatter={(val: any) => formatINR(val)} />
                    <Bar dataKey="amount" fill="#10B981" radius={[0, 6, 6, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  );
};
