import React, { useState, useMemo } from 'react';
import GraphView from './GraphView.jsx';
import FindingsPanel from './FindingsPanel.jsx';

const DEMO_NODES = [
  { id: 'demo.OrderService', name: 'OrderService', fqcn: 'com.acme.order.OrderService', kind: 'class', complexity: 34, lineCount: 412 },
  { id: 'demo.OrderRepository', name: 'OrderRepository', fqcn: 'com.acme.order.OrderRepository', kind: 'interface', complexity: 6, lineCount: 58 },
  { id: 'demo.Order', name: 'Order', fqcn: 'com.acme.order.Order', kind: 'record', complexity: 3, lineCount: 44 },
  { id: 'demo.PaymentGateway', name: 'PaymentGateway', fqcn: 'com.acme.billing.PaymentGateway', kind: 'interface', complexity: 4, lineCount: 22 },
  { id: 'demo.PaymentServiceImpl', name: 'PaymentServiceImpl', fqcn: 'com.acme.billing.PaymentServiceImpl', kind: 'class', complexity: 27, lineCount: 305 },
  { id: 'demo.LegacyMapper', name: 'LegacyMapper', fqcn: 'com.acme.util.LegacyMapper', kind: 'class', complexity: 41, lineCount: 520 },
  { id: 'demo.OrderStatus', name: 'OrderStatus', fqcn: 'com.acme.order.OrderStatus', kind: 'enum', complexity: 2, lineCount: 12 }
];

const DEMO_EDGES = [
  { source: 'demo.OrderService', target: 'demo.OrderRepository' },
  { source: 'demo.OrderService', target: 'demo.Order' },
  { source: 'demo.OrderService', target: 'demo.PaymentGateway' },
  { source: 'demo.OrderService', target: 'demo.OrderStatus' },
  { source: 'demo.PaymentServiceImpl', target: 'demo.PaymentGateway' },
  { source: 'demo.OrderRepository', target: 'demo.Order' },
  { source: 'demo.LegacyMapper', target: 'demo.Order' },
  { source: 'demo.PaymentServiceImpl', target: 'demo.LegacyMapper' }
];

const DEMO_FINDINGS = [
  { target: 'com.acme.util.LegacyMapper', severity: 'high', message: 'Complexidade 41 e 520 linhas — candidato a extração de classe.' },
  { target: 'com.acme.order.OrderService', severity: 'high', message: 'Complexidade 34 concentrada em processarPedido(). Fatie por regra de status.' },
  { target: 'com.acme.billing.PaymentServiceImpl#validarCartao#1', severity: 'med', message: 'Método sem chamadas conhecidas — provável código morto.' },
  { target: 'com.acme.util', severity: 'med', message: 'Duplicação: LegacyMapper e OrderConverter compartilham blocos idênticos.' },
  { target: 'com.acme.order.OrderStatus', severity: 'low', message: 'Enum coeso. Nenhuma ação necessária.' }
];

export default function App() {
  const [rootPath, setRootPath] = useState('');
  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState(null);
  const [result, setResult] = useState(null);
  const [mode, setMode] = useState('demo'); // 'demo' | 'live'

  const nodes = result?.graph?.nodes ?? DEMO_NODES;
  const edges = result?.graph?.edges ?? DEMO_EDGES;

  const findings = useMemo(() => {
    if (result) {
      return (result.suggestions ?? []).map(s => ({
        target: s.target,
        message: s.message,
        severity: s.kind === 'remover-codigo-morto' ? 'med' : 'high'
      }));
    }
    return DEMO_FINDINGS;
  }, [result]);

  const stats = useMemo(() => {
    if (result) {
      return [
        { num: result.typeCount, lbl: 'tipos' },
        { num: result.methodCount, lbl: 'métodos' },
        { num: result.duplicateGroups, lbl: 'grupos duplicados' },
        { num: (result.report?.debtScore ?? 0).toFixed(0), lbl: 'índice de dívida' }
      ];
    }
    return [
      { num: DEMO_NODES.length, lbl: 'tipos (demo)' },
      { num: 24, lbl: 'métodos (demo)' },
      { num: 2, lbl: 'grupos duplicados' },
      { num: '58', lbl: 'índice de dívida' }
    ];
  }, [result]);

  async function runAnalysis(e) {
    e.preventDefault();
    if (!rootPath.trim()) return;
    setAnalyzing(true);
    setError(null);
    try {
      const res = await fetch('/api/analyze', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ rootPath: rootPath.trim() })
      });
      if (!res.ok) {
        const body = await res.json().catch(() => ({}));
        throw new Error(body.error || 'Falha na análise');
      }
      const data = await res.json();
      setResult(data);
      setMode('live');
    } catch (err) {
      setError(err.message);
    } finally {
      setAnalyzing(false);
    }
  }

  return (
    <div className="app">
      <header className="app-header">
        <div className="brand">
          <h1>ArchaCode</h1>
          <span className="tagline">arqueólogo de código-fonte Java</span>
        </div>
        <span className="header-note">
          {mode === 'live' ? `análise ${result.projectId.slice(0, 8)}` : 'dados demonstrativos'}
        </span>
      </header>

      <div className="panel">
        <h2>Analisar projeto</h2>
        <p className="sub">Informe o caminho local de um projeto Java para reconstruir sua estrutura.</p>
        <form onSubmit={runAnalysis} style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <div className="field" style={{ flex: 1, minWidth: 260 }}>
            <label htmlFor="rootPath">Caminho do projeto</label>
            <input
              id="rootPath"
              type="text"
              value={rootPath}
              onChange={e => setRootPath(e.target.value)}
              placeholder="/home/dev/projetos/legado"
              autoComplete="off"
            />
          </div>
          <div style={{ alignSelf: 'flex-end' }}>
            <button className="btn" type="submit" disabled={analyzing}>
              {analyzing ? 'Escavando…' : 'Iniciar escavação'}
            </button>
          </div>
        </form>
        {error && (
          <p style={{ color: 'var(--alert)', fontSize: 13, marginBottom: 0 }} role="alert">
            {error}
          </p>
        )}
      </div>

      <div className="stat-row">
        {stats.map(s => (
          <div className="stat" key={s.lbl}>
            <div className="num">{s.num}</div>
            <div className="lbl">{s.lbl}</div>
          </div>
        ))}
      </div>

      <div className="layout">
        <section>
          <div className="panel" style={{ padding: 0 }}>
            <div style={{ padding: '20px 20px 0' }}>
              <h2>Arquitetura</h2>
              <p className="sub">Tipos como nós; arestas indicam chamadas entre métodos agrupadas por tipo.</p>
            </div>
            <GraphView nodes={nodes} edges={edges} />
          </div>
        </section>

        <aside>
          <div className="panel">
            <h2>Dívida técnica</h2>
            <p className="sub">Sinais ordenados por severidade, a partir de complexidade, duplicação e código morto.</p>
            <FindingsPanel findings={findings} />
          </div>
        </aside>
      </div>

      <p className="footer-note">
        ArchaCode MVP — análise estática Java (JavaParser), grafo Neo4j e visualização React.
        Este README e a interface não incluem instruções de publicação externa.
      </p>
    </div>
  );
}
