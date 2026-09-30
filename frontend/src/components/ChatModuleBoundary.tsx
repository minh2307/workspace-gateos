import React from 'react';
import { AlertTriangle } from 'lucide-react';

export class ChatModuleBoundary extends React.Component<React.PropsWithChildren, { failed: boolean }> {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  render() {
    if (!this.state.failed) return this.props.children;
    return <section className="card empty-state" role="alert"><div className="empty-icon"><AlertTriangle size={30}/></div><h2>Trợ lý tạm thời không thể hiển thị</h2><p>Vui lòng tải lại trang hoặc thử lại sau.</p></section>;
  }
}
