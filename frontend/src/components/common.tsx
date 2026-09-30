import React, { useEffect, useRef, useState } from 'react';
import { AlertTriangle, Inbox, Search, X } from 'lucide-react';
import { getStatusLabel } from '../utils';

export function Loading({ text = 'Đang tải...' }: { text?: string }) {
  return <div className="loading-container"><div className="spinner spinner-lg" /><p>{text}</p></div>;
}

export function EmptyState({ icon, title = 'Không có dữ liệu', message = '', action }: { icon?: React.ReactNode; title?: string; message?: string; action?: React.ReactNode }) {
  return <div className="empty-state"><div className="empty-icon">{icon || <Inbox size={34} strokeWidth={1.8} />}</div><h3>{title}</h3>{message && <p>{message}</p>}{action}</div>;
}

export function ErrorState({ message = 'Đã xảy ra lỗi.', onRetry }: { message?: string; onRetry?: () => void }) {
  return <div className="empty-state empty-state-error"><div className="empty-icon"><AlertTriangle size={34} strokeWidth={1.8} /></div><h3>Lỗi</h3><p>{message}</p>{onRetry && <button className="btn btn-primary" onClick={onRetry}>Thử lại</button>}</div>;
}

export function StatusBadge({ status }: { status: string }) {
  const classMap: Record<string, string> = {
    ACTIVE: 'badge-success', PAID: 'badge-success', SUCCESS: 'badge-success', RESOLVED: 'badge-success', CHECKED_IN: 'badge-success', ISSUED: 'badge-success', AVAILABLE: 'badge-success', COMPLETED: 'badge-success',
    PENDING: 'badge-warning', MAINTENANCE: 'badge-warning', QR_GENERATED: 'badge-warning', INVESTIGATING: 'badge-warning', RESERVED: 'badge-warning', MEDIUM: 'badge-warning',
    CLOSED: 'badge-danger', CANCELLED: 'badge-danger', FAILED: 'badge-danger', EXPIRED: 'badge-danger', OPEN: 'badge-danger', CRITICAL: 'badge-danger', HIGH: 'badge-danger', TEMPORARY_STOP: 'badge-danger',
    CONFIRMED: 'badge-info', CREATED: 'badge-info', LOW: 'badge-info',
  };
  return <span className={`badge ${classMap[status] || 'badge-neutral'}`}>{getStatusLabel(status)}</span>;
}

export function Modal({ isOpen, onClose, title, children, footer }: { isOpen: boolean; onClose: () => void; title: string; children: React.ReactNode; footer?: React.ReactNode }) {
  if (!isOpen) return null;
  return (
    <div className="modal-overlay" onClick={onClose} role="dialog" aria-modal="true" aria-label={title}>
      <div className="modal" onClick={e => e.stopPropagation()}>
        <div className="modal-header">
          <h2>{title}</h2>
          <button className="btn btn-ghost btn-icon" onClick={onClose} aria-label="Đóng"><X size={18} /></button>
        </div>
        {children}
        {footer && <div className="modal-footer">{footer}</div>}
      </div>
    </div>
  );
}

export interface ConfirmModalProps {
  open: boolean;
  title: string;
  message: string;
  confirmText?: string;
  cancelText?: string;
  variant?: 'default' | 'warning' | 'danger';
  loading?: boolean;
  onConfirm: () => void | Promise<void>;
  onCancel: () => void;
}

export function ConfirmModal({
  open,
  title,
  message,
  confirmText = 'Xác nhận',
  cancelText = 'Hủy',
  variant = 'default',
  loading: externalLoading = false,
  onConfirm,
  onCancel,
}: ConfirmModalProps) {
  const [internalLoading, setInternalLoading] = useState(false);
  const confirmRef = useRef<HTMLButtonElement>(null);
  const loading = externalLoading || internalLoading;
  const buttonVariant = variant === 'danger' ? 'btn-danger' : variant === 'warning' ? 'btn-secondary' : 'btn-primary';

  useEffect(() => {
    if (!open) return;
    const previous = document.activeElement as HTMLElement | null;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !loading) onCancel();
    };
    document.addEventListener('keydown', handleKeyDown);
    setTimeout(() => confirmRef.current?.focus(), 0);
    return () => {
      document.removeEventListener('keydown', handleKeyDown);
      previous?.focus?.();
    };
  }, [open, loading, onCancel]);

  if (!open) return null;

  const handleConfirm = async () => {
    if (loading) return;
    setInternalLoading(true);
    try {
      await onConfirm();
    } finally {
      setInternalLoading(false);
    }
  };

  return (
    <div className="modal-overlay" role="presentation" onMouseDown={() => { if (!loading) onCancel(); }}>
      <div className={`modal confirm-modal confirm-modal-${variant}`} role="dialog" aria-modal="true" aria-labelledby="confirm-title" aria-describedby="confirm-message" onMouseDown={e => e.stopPropagation()}>
        <div className="modal-header">
          <h2 id="confirm-title">{title}</h2>
          <button className="btn btn-ghost btn-icon" onClick={onCancel} disabled={loading} aria-label="Đóng"><X size={18} /></button>
        </div>
        <p id="confirm-message" className="confirm-message">{message}</p>
        <div className="modal-footer">
          <button className="btn btn-secondary" onClick={onCancel} disabled={loading}>{cancelText}</button>
          <button ref={confirmRef} className={`btn ${buttonVariant}`} onClick={handleConfirm} disabled={loading}>
            {loading ? <><span className="spinner" /> Đang xử lý...</> : confirmText}
          </button>
        </div>
      </div>
    </div>
  );
}

export function ConfirmDialog({ isOpen, onClose, onConfirm, title = 'Xác nhận', message, confirmText = 'Xác nhận', cancelText = 'Hủy', variant = 'primary' }: {
  isOpen: boolean; onClose: () => void; onConfirm: () => void | Promise<void>; title?: string; message: string; confirmText?: string; cancelText?: string; variant?: 'primary' | 'danger';
}) {
  return <ConfirmModal open={isOpen} onCancel={onClose} onConfirm={async () => { await onConfirm(); onClose(); }} title={title} message={message} confirmText={confirmText} cancelText={cancelText} variant={variant === 'danger' ? 'danger' : 'default'} />;
}

export function Pagination({ page, totalPages, onPageChange }: { page: number; totalPages: number; onPageChange: (p: number) => void }) {
  if (totalPages <= 1) return null;
  const pages = Array.from({ length: totalPages }, (_, i) => i);
  return (
    <div className="pagination">
      <button disabled={page === 0} onClick={() => onPageChange(page - 1)}>‹</button>
      {pages.map(p => <button key={p} className={p === page ? 'active' : ''} onClick={() => onPageChange(p)}>{p + 1}</button>)}
      <button disabled={page === totalPages - 1} onClick={() => onPageChange(page + 1)}>›</button>
    </div>
  );
}

export function SearchInput({ value, onChange, placeholder = 'Tìm kiếm...' }: { value: string; onChange: (v: string) => void; placeholder?: string }) {
  return (
    <div className="search-wrapper">
      <span className="search-icon"><Search size={16} /></span>
      <input className="form-input" type="text" value={value} onChange={e => onChange(e.target.value)} placeholder={placeholder} aria-label={placeholder} />
    </div>
  );
}

export function Breadcrumb({ items }: { items: { label: string; href?: string }[] }) {
  return (
    <nav className="breadcrumb" aria-label="Breadcrumb">
      {items.map((item, i) => (
        <React.Fragment key={i}>
          {i > 0 && <span className="separator">/</span>}
          {item.href ? <a href={item.href}>{item.label}</a> : <span>{item.label}</span>}
        </React.Fragment>
      ))}
    </nav>
  );
}
