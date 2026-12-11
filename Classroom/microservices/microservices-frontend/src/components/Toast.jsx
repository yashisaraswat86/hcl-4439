export function ToastContainer({ toasts, onDismiss }) {
  if (!toasts.length) return null

  return (
    <div className="toast-container" role="status" aria-live="polite">
      {toasts.map((t) => (
        <div key={t.id} className={`toast toast-${t.type || 'info'}`}>
          <div>
            <div style={{ fontWeight: 600, marginBottom: 2 }}>{t.title}</div>
            {t.message && <div style={{ color: '#cbd5e1', fontSize: 12.5 }}>{t.message}</div>}
          </div>
          <button
            type="button"
            className="toast-close"
            onClick={() => onDismiss(t.id)}
            aria-label="Close notification"
          >
            ×
          </button>
        </div>
      ))}
    </div>
  )
}
