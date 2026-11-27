import React, { useMemo, useRef, useState } from 'react';
import { forceSimulation, forceLink, forceManyBody, forceCenter, forceCollide } from 'd3-force';

const KIND_COLORS = {
  class: '#1d6b54',
  interface: '#4f7fb5',
  enum: '#8a6116',
  record: '#7c5aa0'
};

function GraphView({ nodes, edges }) {
  const svgRef = useRef(null);
  const [selected, setSelected] = useState(null);
  const [showLinks, setShowLinks] = useState(true);

  const sim = useMemo(() => {
    if (!nodes.length) return null;
    const parsed = nodes.map((n, i) => ({
      ...n,
      x: 400 + 120 * Math.cos(i * 2.4),
      y: 280 + 120 * Math.sin(i * 2.4)
    }));
    const links = edges
      .map(e => {
        const s = parsed.find(n => n.id === e.source);
        const t = parsed.find(n => n.id === e.target);
        return s && t ? { source: s, target: t } : null;
      })
      .filter(Boolean);
    const simulation = forceSimulation(parsed)
      .force('charge', forceManyBody().strength(-260))
      .force('center', forceCenter(400, 280))
      .force('collide', forceCollide(26))
      .force('link', forceLink(links).distance(110).strength(0.4))
      .stop();
    for (let i = 0; i < 300; i++) simulation.tick();
    return { nodes: parsed, links };
  }, [nodes, edges]);

  if (!nodes.length) {
    return (
      <div className="empty" style={{ margin: 12 }}>
        <strong>Nenhum grafo carregado</strong>
        Rode uma análise para ver tipos e dependências.
      </div>
    );
  }

  const byId = new Map(sim.nodes.map(n => [n.id, n]));

  return (
    <div>
      <div className="viz-toolbar">
        <button className="chip" onClick={() => setShowLinks(v => !v)}>
          {showLinks ? 'Ocultar arestas' : 'Mostrar arestas'}
        </button>
        {selected && (
          <button className="chip active" onClick={() => setSelected(null)}>
            Limpar seleção
          </button>
        )}
      </div>
      <svg
        ref={svgRef}
        viewBox="0 0 800 560"
        width="100%"
        role="img"
        aria-label="Grafo arquitetural: tipos conectados por dependências"
      >
        {showLinks && sim.links.map(l => {
          const dim = selected && l.source.id !== selected && l.target.id !== selected;
          return (
            <line
              key={l.source.id + '->' + l.target.id}
              x1={l.source.x} y1={l.source.y}
              x2={l.target.x} y2={l.target.y}
              stroke={dim ? '#e0dccf' : '#9aa8a0'}
              strokeWidth={dim ? 0.8 : 1.4}
            />
          );
        })}
        {sim.nodes.map(n => {
          const dim = selected && n.id !== selected;
          const r = 8 + Math.min(18, Math.sqrt(n.complexity || 1) * 3);
          return (
            <g key={n.id} transform={`translate(${n.x},${n.y})`}
               opacity={dim ? 0.25 : 1}
               onClick={() => setSelected(n.id === selected ? null : n.id)}
               style={{ cursor: 'pointer' }}>
              <circle r={r} fill={KIND_COLORS[n.kind] || '#555'} stroke="#fffdf8" strokeWidth="1.5" />
              <text y={r + 12} textAnchor="middle" fontSize="10.5"
                    fill="#5c594e" fontFamily="var(--mono)">
                {n.name}
              </text>
            </g>
          );
        })}
      </svg>
      <div className="legend">
        {Object.entries(KIND_COLORS).map(([kind, color]) => (
          <span key={kind}>
            <span className="swatch" style={{ background: color }} />{kind}
          </span>
        ))}
        <span style={{ marginLeft: 'auto' }}>Tamanho = complexidade</span>
      </div>
      {selected && byId.get(selected) && (
        <div style={{ padding: '10px 14px', borderTop: '1px solid var(--line)', fontSize: 13 }}>
          <code style={{ fontFamily: 'var(--mono)', fontSize: 12.5 }}>
            {byId.get(selected).fqcn}
          </code>
          <div style={{ color: 'var(--ink-soft)', marginTop: 2 }}>
            {byId.get(selected).kind} · complexidade {byId.get(selected).complexity} · {byId.get(selected).lineCount} linhas
          </div>
        </div>
      )}
    </div>
  );
}

export default GraphView;
