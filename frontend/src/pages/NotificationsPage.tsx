import React, { useState, useEffect } from 'react';
import { Bell, CheckCheck } from 'lucide-react';
import { useOutletContext } from 'react-router-dom';
import api from '../services/api';
import { AppNotification } from '../types';
import { formatDate } from '../utils/formatters';

export const NotificationsPage: React.FC = () => {
  const outletContext = useOutletContext<{ refreshKey?: number; triggerRefresh?: () => void } | undefined>();
  const refreshKey = outletContext?.refreshKey ?? 0;
  const triggerRefresh = outletContext?.triggerRefresh;

  const [notifications, setNotifications] = useState<AppNotification[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    fetchNotifications();
  }, [refreshKey]);

  const fetchNotifications = async () => {
    try {
      setLoading(true);
      const res: any = await api.get('/notifications');
      if (res.success) setNotifications(res.data);
    } catch (e) {
      console.error(e);
    } finally {
      setLoading(false);
    }
  };

  const handleMarkAsRead = async (id: number) => {
    try {
      await api.patch(`/notifications/${id}/read`);
      setNotifications(prev =>
        prev.map(n => (n.id === id ? { ...n, read: true } : n))
      );
      triggerRefresh?.();
    } catch (e) {}
  };

  const handleMarkAllAsRead = async () => {
    try {
      await api.patch('/notifications/mark-all-read');
      setNotifications(prev => prev.map(n => ({ ...n, read: true })));
      triggerRefresh?.();
    } catch (e) {}
  };

  return (
    <div className="space-y-6 max-w-4xl">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            Notification Center
          </h1>
          <p className="text-sm text-slate-500">
            System alerts, budget threshold warnings and milestone updates.
          </p>
        </div>
        {notifications.some(n => !n.read) && (
          <button
            onClick={handleMarkAllAsRead}
            className="flex items-center gap-2 px-3.5 py-1.5 border border-slate-200 dark:border-slate-800 rounded-xl text-xs font-semibold text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            <CheckCheck className="w-4 h-4" /> Mark all read
          </button>
        )}
      </div>

      <div className="bg-white dark:bg-navy-900 border border-slate-200 dark:border-slate-800 rounded-2xl overflow-hidden shadow-xs divide-y divide-slate-100 dark:divide-slate-800">
        {loading ? (
          <div className="p-8 text-center text-xs text-slate-400">Loading notifications...</div>
        ) : notifications.length > 0 ? (
          notifications.map((notif) => (
            <div
              key={notif.id}
              className={`p-4.5 flex items-start justify-between gap-4 transition-colors ${
                notif.read ? 'opacity-70' : 'bg-brand-50/20 dark:bg-brand-950/20'
              }`}
            >
              <div className="flex items-start gap-3.5">
                <div className="p-2 rounded-xl bg-slate-100 dark:bg-slate-800 text-brand-600 shrink-0 mt-0.5">
                  <Bell className="w-4 h-4" />
                </div>
                <div>
                  <h4 className="text-sm font-semibold text-slate-900 dark:text-white">
                    {notif.title}
                  </h4>
                  <p className="text-xs text-slate-500 dark:text-slate-400 mt-1 leading-relaxed">
                    {notif.message}
                  </p>
                  <span className="text-[10px] text-slate-400 mt-2 block">
                    {formatDate(notif.createdAt)}
                  </span>
                </div>
              </div>

              {!notif.read && (
                <button
                  onClick={() => handleMarkAsRead(notif.id)}
                  className="text-xs font-semibold text-brand-600 dark:text-brand-400 hover:underline shrink-0"
                >
                  Mark read
                </button>
              )}
            </div>
          ))
        ) : (
          <div className="p-12 text-center text-slate-400 text-sm">
            All caught up! No notifications to show.
          </div>
        )}
      </div>
    </div>
  );
};
