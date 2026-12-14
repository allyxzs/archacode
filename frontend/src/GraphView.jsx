import React, { useMemo, useState } from 'react';
import { forceSimulation, forceLink, forceManyBody, forceCenter, forceCollide } from 'd3-force';
import { edgeKindLabel } from './lib.js';

const KIND_COLORS = {
  class: '#9a4a1f',
  interface: '#2e6f6a',
  enum: '#b98a1d',
  record: '#6d4c7d',
  annotation: '#8a3b5e'
};

function GraphView({ nodes, edges, selectedId, onSelect }) {
  const [showLinks, setShowLinks] = useState(true);

  const sim = useMemo(() => {
    if (!nodes.length) return null;
    const parsed = nodes.map((n, i) => ({
      ...n,
      x: 400 + 270 * Math.cos(i * 2.4),
      y: 270 + 185 * Math.sin(i * 2.4)
    }));
    const links = edges
      .map(e => {
        const s = parsed.find(n => n.id === e.source);
        const t = parsed.find(n => n.id === e.target);
        return s && t ? { ...e, source: s, target: t } : null;
      })
      .filter(Boolean);
    const simulation = forceSimulation(parsed)
      .force('charge', forceManyBody().strength(-900))
      .force('center', forceCenter(400, 270))
      .force('collide', forceCollide(52))
      .force('link', forceLink(links).distance(165).strength(0.3))
      .stop();
    for (let i = 0; i < 300; i++) simulation.tick();
    for (const n of parsed) {
      n.x = Math.max(46, Math.min(754, n.x));
      n.y = Math.max(40, Math.min(500, n.y));
    }
    return { nodes: parsed, links };
  }, [nodes, edges]);

  if (!nodes.length) {
    return (
      <div className="empty">
        <strong>Nenhum tipo neste filtro</strong>
        Ajuste a busca, o pacote ou o tipo para ver o sítio de novo.
      </div>
    );
  }

  const selected = sim.nodes.find(n => n.id === selectedId) ?? null;

  return (
    <div>
      <div className="viz-toolbar">
        <button type="button" className="chip" aria-pressed={showLinks}
          onClick={() => setShowLinks(v => !v)}>
          {showLinks ? 'Ocultar arestas' : 'Mostrar arestas'}
        </button>
        {selected && (
          <button type="button" className="chip chip-active" onClick={() => onSelect(null)}>
            Limpar seleção
          </button>
        )}
        <span className="viz-count">{nodes.length} tipos · {edges.length} arestas</span>
      </div>
      <svg viewBox="0 0 800 540" width="100%" role="group"
        aria-label="Grafo arquitetural: tipos conectados por chamadas e dependências">
        {showLinks && sim.links.map(l => {
          const dim = selected && l.source.id !== selected.id && l.target.id !== selected.id;
          return (
            <line key={`${l.source.id}->${l.target.id}:${l.kind}`}
              x1={l.source.x} y1={l.source.y} x2={l.target.x} y2={l.target.y}
              stroke={dim ? '#e3d9c6' : '#a08b6d'}
              strokeWidth={dim ? 0.8 : Math.min(4, 1 + Math.sqrt(l.count ?? 1))}
              strokeDasharray={l.kind === 'chamada' ? undefined : '5 4'}>
              <title>{`${l.source.name} → ${l.target.name} (${edgeKindLabel(l.kind)} ×${l.count ?? 1})`}</title>
            </line>
          );
        })}
        {sim.nodes.map(n => {
          const dim = selected && n.id !== selected.id;
          const r = 9 + Math.min(19, Math.sqrt(n.complexity || 1) * 3);
          const label = n.name.length > 20 ? `${n.name.slice(0, 19)}…` : n.name;
          return (
            <g key={n.id} transform={`translate(${n.x},${n.y})`} opacity={dim ? 0.28 : 1}
              tabIndex={0} role="button"
              aria-label={`${n.fqcn}, ${n.kind}, complexidade ${n.complexity}`}
              aria-pressed={n.id === selectedId}
              onClick={() => onSelect(n.id === selectedId ? null : n.id)}
              onKeyDown={e => {
                if (e.key === 'Enter' || e.key === ' ') {
                  e.preventDefault();
                  onSelect(n.id === selectedId ? null : n.id);
                }
              }}
              style={{ cursor: 'pointer' }}>
              <title>{`${n.fqcn} · ${n.kind} · complexidade ${n.complexity} · ${n.lineCount} linhas`}</title>
              <circle r={r} fill={KIND_COLORS[n.kind] ?? '#5c594e'}
                stroke={n.id === selectedId ? '#2b1d12' : '#f7efe0'}
                strokeWidth={n.id === selectedId ? 3 : 1.6} />
              {(n.deadMethodCount ?? 0) > 0 && (
                <g transform={`translate(${r - 2},${-r + 2})`}>
                  <circle r="8" fill="#2b1d12" stroke="#f7efe0" strokeWidth="1.4" />
                  <text textAnchor="middle" dy="3.5" fontSize="9" fill="#f7efe0"
                    fontFamily="ui-monospace, monospace">{n.deadMethodCount}</text>
                </g>
              )}
              <text y={r + 13} textAnchor="middle" fontSize="11" fill="#4a3a28"
                fontFamily="ui-monospace, monospace">{label}</text>
            </g>
          );
        })}
      </svg>
      <div className="legend">
        {Object.entries(KIND_COLORS).map(([kind, color]) => (
          <span key={kind}><span className="swatch" style={{ background: color }} />{kind}</span>
        ))}
        <span>— chamada · - - dependência</span>
        <span style={{ marginLeft: 'auto' }}>tamanho = complexidade · selo = métodos mortos</span>
      </div>
    </div>
  );
}

export default GraphView;
