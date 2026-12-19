import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../api/apiClient';

const QUICK_PROMPTS = [
  'How big should my emergency fund be for variable income?',
  'Split a 50000 monthly income using the 50/30/20 rule',
  'Summarize my saved savings goals'
];

const WELCOME_MESSAGE = {
  id: 'welcome',
  role: 'assistant',
  text:
    'Hi! I am your FinanceWise AI Coach. Ask about your saved budget plans or savings goals, ' +
    'calculate 50/30/20 splits and savings timelines with exact Java math, or explore timeless ' +
    'personal finance guidelines.',
  toolsUsed: [],
  guidelinesUsed: [],
  source: null
};

function scoreBarClass(score) {
  if (score >= 70) return 'bg-success';
  if (score >= 40) return 'bg-warning';
  return 'bg-danger';
}

function sourceBadge(source) {
  if (source === 'FALLBACK') {
    return (
      <span className="badge bg-warning text-dark">
        <i className="bi bi-shield-exclamation me-1" />
        FALLBACK
      </span>
    );
  }
  if (source === 'GUIDE') {
    return (
      <span className="badge bg-info text-dark">
        <i className="bi bi-compass me-1" />
        GUIDE
      </span>
    );
  }
  if (source === 'AI') {
    return (
      <span className="badge bg-primary">
        <i className="bi bi-stars me-1" />
        AI
      </span>
    );
  }
  return null;
}

export default function AiCoachPanel() {
  const [activeTab, setActiveTab] = useState('audit');

  // Financial Audit tab state
  const [audit, setAudit] = useState(null);
  const [auditLoading, setAuditLoading] = useState(false);
  const [auditError, setAuditError] = useState(null);

  // AI Coach Chat tab state
  const [messages, setMessages] = useState([WELCOME_MESSAGE]);
  const [chatInput, setChatInput] = useState('');
  const [chatLoading, setChatLoading] = useState(false);
  const [chatError, setChatError] = useState(null);
  const chatEndRef = useRef(null);

  useEffect(() => {
    if (activeTab === 'chat' && chatEndRef.current) {
      chatEndRef.current.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }
  }, [messages, chatLoading, activeTab]);

  const handleRunAudit = async () => {
    setAuditLoading(true);
    setAuditError(null);
    try {
      const data = await apiFetch('/api/ai/analyze', { method: 'POST' });
      setAudit(data);
    } catch (err) {
      setAuditError({
        type: err.status === 429 || err.isRateLimited ? 'warning' : 'danger',
        text: err.message
      });
    } finally {
      setAuditLoading(false);
    }
  };

  const sendChatMessage = async (rawText) => {
    const trimmed = (rawText ?? chatInput).trim();
    if (!trimmed || chatLoading) return;

    setChatError(null);
    const userMsg = {
      id: `user-${Date.now()}`,
      role: 'user',
      text: trimmed
    };
    setMessages((prev) => [...prev, userMsg]);
    setChatInput('');
    setChatLoading(true);

    try {
      const data = await apiFetch('/api/ai/chat', {
        method: 'POST',
        body: JSON.stringify({ message: trimmed })
      });
      const assistantMsg = {
        id: `ai-${Date.now()}`,
        role: 'assistant',
        text: data.reply,
        model: data.model,
        toolsUsed: data.toolsUsed || [],
        guidelinesUsed: data.guidelinesUsed || [],
        source: data.source || 'AI'
      };
      setMessages((prev) => [...prev, assistantMsg]);
    } catch (err) {
      setChatError({
        type: err.status === 429 || err.isRateLimited ? 'warning' : 'danger',
        text: err.message
      });
    } finally {
      setChatLoading(false);
    }
  };

  const handleChatSubmit = (e) => {
    e.preventDefault();
    sendChatMessage(chatInput);
  };

  const renderAlert = (errorObj) => {
    if (!errorObj) return null;
    return (
      <div className={`alert alert-${errorObj.type} mt-3 mb-0`} role="alert">
        <i
          className={`bi ${
            errorObj.type === 'warning' ? 'bi-hourglass-split' : 'bi-exclamation-triangle-fill'
          } me-2`}
        />
        {errorObj.text}
      </div>
    );
  };

  return (
    <div className="card shadow-sm border-primary mb-5">
      <div className="card-header bg-primary text-white d-flex flex-wrap justify-content-between align-items-center gap-2">
        <h5 className="mb-0">
          <i className="bi bi-robot me-2" />
          FinanceWise AI Coach
        </h5>
        <span className="badge bg-light text-primary fw-semibold">
          <i className="bi bi-shield-check me-1" />
          Tool-Verified + RAG
        </span>
      </div>

      <div className="card-body">
        {/* Tabs */}
        <ul className="nav nav-tabs mb-4" role="tablist">
          <li className="nav-item" role="presentation">
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'audit'}
              className={`nav-link fw-semibold ${activeTab === 'audit' ? 'active' : ''}`}
              onClick={() => setActiveTab('audit')}
            >
              <i className="bi bi-clipboard2-pulse me-1" />
              Financial Audit
            </button>
          </li>
          <li className="nav-item" role="presentation">
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'chat'}
              className={`nav-link fw-semibold ${activeTab === 'chat' ? 'active' : ''}`}
              onClick={() => setActiveTab('chat')}
            >
              <i className="bi bi-chat-dots me-1" />
              AI Coach Chat
            </button>
          </li>
        </ul>

        {/* Financial Audit Tab */}
        {activeTab === 'audit' && (
          <div>
            <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-3">
              <p className="text-muted mb-0">
                Generate a personalized financial health audit using your saved budgets, savings
                goals, and curated FinanceWise guidelines.
              </p>
              <button
                type="button"
                className="btn btn-primary"
                onClick={handleRunAudit}
                disabled={auditLoading}
              >
                {auditLoading ? (
                  <>
                    <span
                      className="spinner-border spinner-border-sm me-2"
                      role="status"
                      aria-hidden="true"
                    />
                    Analyzing...
                  </>
                ) : (
                  <>
                    <i className="bi bi-stars me-2" />
                    Run Financial Audit
                  </>
                )}
              </button>
            </div>

            {renderAlert(auditError)}

            {!audit && !auditLoading && !auditError && (
              <div className="bg-body-tertiary rounded p-4 text-center text-muted border">
                <i className="bi bi-clipboard-data fs-2 d-block mb-2 text-primary" />
                Click <strong>Run Financial Audit</strong> to score your current savings rate and
                receive tailored action steps.
              </div>
            )}

            {audit && (
              <div className="mt-3">
                <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                  <div className="d-flex align-items-center gap-2 flex-wrap">
                    <h6 className="fw-bold mb-0">Health Score: {audit.healthScore}/100</h6>
                    <span className={`badge ${scoreBarClass(audit.healthScore)}`}>
                      {audit.healthStatus}
                    </span>
                    {sourceBadge(audit.source)}
                  </div>
                  <span className="small text-muted">Currency: {audit.currency}</span>
                </div>

                <div className="progress mb-3" style={{ height: '20px' }}>
                  <div
                    className={`progress-bar ${scoreBarClass(audit.healthScore)}`}
                    role="progressbar"
                    style={{ width: `${Math.max(0, Math.min(100, audit.healthScore))}%` }}
                    aria-valuenow={audit.healthScore}
                    aria-valuemin="0"
                    aria-valuemax="100"
                  >
                    {audit.healthScore}%
                  </div>
                </div>

                <p className="mb-3">{audit.summary}</p>

                {!audit.hasSavedData && (
                  <div className="alert alert-info d-flex flex-wrap align-items-center justify-content-between gap-2">
                    <span>
                      <i className="bi bi-info-circle-fill me-2" />
                      Add your first budget plan or savings goal to unlock a personalized score.
                    </span>
                    <div className="d-flex gap-2">
                      <Link to="/budget-planner" className="btn btn-sm btn-primary">
                        Budget Planner
                      </Link>
                      <Link to="/savings-planner" className="btn btn-sm btn-success">
                        Savings Planner
                      </Link>
                    </div>
                  </div>
                )}

                <div className="row g-3">
                  <div className="col-md-6">
                    <div className="border rounded p-3 h-100 bg-body-tertiary">
                      <h6 className="fw-bold text-success mb-2">
                        <i className="bi bi-check-circle me-1" />
                        Strengths
                      </h6>
                      <ul className="mb-0 ps-3">
                        {(audit.strengths || []).map((item, idx) => (
                          <li key={idx} className="mb-1">
                            {item}
                          </li>
                        ))}
                      </ul>
                    </div>
                  </div>

                  <div className="col-md-6">
                    <div className="border rounded p-3 h-100 bg-body-tertiary">
                      <h6 className="fw-bold text-primary mb-2">
                        <i className="bi bi-list-check me-1" />
                        Action Steps
                      </h6>
                      <ol className="mb-0 ps-3">
                        {(audit.actionSteps || []).map((step, idx) => (
                          <li key={idx} className="mb-1">
                            {step}
                          </li>
                        ))}
                      </ol>
                    </div>
                  </div>
                </div>

                {audit.goalTip && (
                  <div className="alert alert-success mt-3 mb-0">
                    <i className="bi bi-piggy-bank-fill me-2" />
                    <strong>Goal Tip:</strong> {audit.goalTip}
                  </div>
                )}
              </div>
            )}
          </div>
        )}

        {/* AI Coach Chat Tab */}
        {activeTab === 'chat' && (
          <div>
            {/* Quick Starter Prompt Chips */}
            <div className="mb-3">
              <div className="small text-muted fw-semibold mb-2">Quick prompts:</div>
              <div className="d-flex flex-wrap gap-2">
                {QUICK_PROMPTS.map((prompt) => (
                  <button
                    key={prompt}
                    type="button"
                    className="btn btn-sm btn-outline-primary rounded-pill"
                    disabled={chatLoading}
                    onClick={() => sendChatMessage(prompt)}
                  >
                    {prompt}
                  </button>
                ))}
              </div>
            </div>

            {/* Chat History */}
            <div
              className="border rounded p-3 mb-3 bg-body-tertiary"
              style={{ maxHeight: '380px', overflowY: 'auto' }}
            >
              {messages.map((msg) => (
                <div
                  key={msg.id}
                  className={`d-flex flex-column mb-3 ${
                    msg.role === 'user' ? 'align-items-end' : 'align-items-start'
                  }`}
                >
                  <div
                    className={`rounded-3 px-3 py-2 shadow-sm ${
                      msg.role === 'user' ? 'bg-primary text-white' : 'bg-body border'
                    }`}
                    style={{ maxWidth: '85%', whiteSpace: 'pre-wrap' }}
                  >
                    {msg.text}
                  </div>

                  {msg.role === 'assistant' &&
                    ((msg.toolsUsed && msg.toolsUsed.length > 0) ||
                      (msg.guidelinesUsed && msg.guidelinesUsed.length > 0) ||
                      msg.source === 'FALLBACK') && (
                      <div className="d-flex flex-wrap gap-1 mt-1">
                        {msg.source === 'FALLBACK' && sourceBadge('FALLBACK')}
                        {(msg.toolsUsed || []).map((tool, idx) => (
                          <span
                            key={`tool-${idx}`}
                            className="badge rounded-pill text-bg-secondary"
                            title="Deterministic Java tool invoked"
                          >
                            <i className="bi bi-tools me-1" />
                            {tool}
                          </span>
                        ))}
                        {(msg.guidelinesUsed || []).map((guide, idx) => (
                          <span
                            key={`guide-${idx}`}
                            className="badge rounded-pill text-bg-info"
                            title="FinanceWise guideline retrieved via RAG"
                          >
                            <i className="bi bi-book me-1" />
                            {guide}
                          </span>
                        ))}
                      </div>
                    )}
                </div>
              ))}

              {chatLoading && (
                <div className="d-flex align-items-center gap-2 text-muted small">
                  <span className="spinner-border spinner-border-sm text-primary" role="status" />
                  Thinking and verifying numbers...
                </div>
              )}
              <div ref={chatEndRef} />
            </div>

            {/* Chat Input */}
            <form onSubmit={handleChatSubmit}>
              <div className="input-group">
                <input
                  type="text"
                  className="form-control"
                  placeholder="Ask about budgeting, savings timelines, or your saved goals..."
                  maxLength={1000}
                  value={chatInput}
                  disabled={chatLoading}
                  onChange={(e) => setChatInput(e.target.value)}
                  aria-label="Message AI Financial Coach"
                />
                <button
                  type="submit"
                  className="btn btn-primary"
                  disabled={chatLoading || !chatInput.trim()}
                >
                  <i className="bi bi-send me-1" />
                  Send
                </button>
              </div>
              {chatInput.length >= 850 && (
                <div className="form-text text-end">{chatInput.length}/1000 characters</div>
              )}
            </form>

            {renderAlert(chatError)}
          </div>
        )}
      </div>
    </div>
  );
}
