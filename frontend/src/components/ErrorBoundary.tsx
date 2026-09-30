import React from 'react';
import { AlertTriangle } from 'lucide-react';

interface ErrorBoundaryState {
  hasError: boolean;
  message?: string;
}

export class ErrorBoundary extends React.Component<React.PropsWithChildren, ErrorBoundaryState> {
  state: ErrorBoundaryState = { hasError: false };

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return { hasError: true, message: error.message };
  }

  componentDidCatch(error: Error, info: React.ErrorInfo) {
    console.error('[UI_ERROR_BOUNDARY]', error, info.componentStack);
  }

  render() {
    if (!this.state.hasError) return this.props.children;
    return (
      <main className="container page-content">
        <div className="card empty-state" role="alert">
          <div className="empty-icon"><AlertTriangle size={34} /></div>
          <h1>Trang gặp lỗi hiển thị</h1>
          <p>SmartPark đã chặn white screen. Bạn có thể thử tải lại trang hoặc quay về dashboard.</p>
          <div className="flex gap-sm" style={{ justifyContent: 'center', marginTop: 16 }}>
            <button className="btn btn-primary" onClick={() => window.location.reload()}>Tải lại</button>
            <a className="btn btn-secondary" href="/">Về trang chủ</a>
          </div>
        </div>
      </main>
    );
  }
}
