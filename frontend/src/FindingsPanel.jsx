import { severityOf } from './lib.js';

export default function FindingsPanel({ findings }) {
  if (!findings?.length) {
    return (
      <div className="empty">
        <strong>Sem achados</strong>
        Nenhuma sugestão para esta escavação — ou o sítio está limpo, ou é pequeno demais.
      </div>
    );
  }
  return (
    <div>
      {findings.map((f, i) => {
        const sev = severityOf(f);
        return (
          <div className="finding" key={`${f.target}-${i}`}>
            <span className={`dot sev-${f.severity ?? 'med'}`} aria-hidden="true" />
            <div className="body">
              <div className="where">{f.target}</div>
              <div className="what">{f.message}</div>
            </div>
            <span className={`badge ${sev.cls}`}>{sev.label}</span>
          </div>
        );
      })}
    </div>
  );
}
