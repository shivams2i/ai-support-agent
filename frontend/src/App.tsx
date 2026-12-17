import { useState } from 'react';
import ChatPage from './components/ChatPage';
import TracesPage from './components/TracesPage';

export default function App() {
  const [page, setPage] = useState<'chat' | 'traces'>('chat');

  return (
    <div className="app">
      <header className="header">
        <div className="logo">🛍 ShopEasy · AI Support Agent</div>
        <nav>
          <button className={page === 'chat' ? 'tab active' : 'tab'} onClick={() => setPage('chat')}>
            Support chat
          </button>
          <button className={page === 'traces' ? 'tab active' : 'tab'} onClick={() => setPage('traces')}>
            Traces
          </button>
        </nav>
      </header>
      {/* Keep the chat mounted so switching tabs does not lose the conversation */}
      <div style={{ display: page === 'chat' ? 'block' : 'none' }}>
        <ChatPage />
      </div>
      {page === 'traces' && <TracesPage />}
    </div>
  );
}
