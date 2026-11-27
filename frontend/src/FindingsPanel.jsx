const SEV_LABEL = {
  high: { label: 'alta', cls: 'badge-high' },
  med: { label: 'média', cls: 'badge-med' },
  low: { label: 'baixa', cls: 'badge-low' }
};

export default function FindingsPanel({ findings }) {
  if (!findings.length) {
    return (
      <div className="empty">
        <strong>Sem achados ainda</strong>
        Analise um projeto para gerar o relatório de dívida técnica.
      </div>
    );
  }
  return (
    <div>
      {findings.map((f, i) => (
        <div className="finding" key={i}>
          <span className={`dot sev-${f.severity}`} aria-hidden="true" />
          <div className="body">
            <div className="where">{f.target}</div>
            <div className="what">{f.message}</div>
          </div>
          <span className={`badge ${SEV_LABEL[f.severity].cls}`} style={{ marginLeft: 'auto' }}>
            {SEV_LABEL[f.severity].label}
          </span>
        </div>
      ))}
    </div>
  );
}
