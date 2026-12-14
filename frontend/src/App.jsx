import React, { useMemo, useState } from 'react';
import GraphView from './GraphView.jsx';
import FindingsPanel from './FindingsPanel.jsx';
import { DEMO_RESULT } from './demo.js';
import {
  statsFor, packagesOf, kindsOf, filterNodes, edgesFor,
  methodsOfType, deadIdsOf, reportMarkdown, downloadText, formatNumber
} from './lib.js';

export default function App() {
  const [rootPath, setRootPath] = useState('');
  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState(null);
  const [result, setResult] = useState(DEMO_RESULT);
  const [isDemo, setIsDemo] = useState(true);
  const [query, setQuery] = useState('');
  const [packageName, setPackageName] = useState('');
  const [kind, setKind] = useState('');
  const [selectedId, setSelectedId] = useState(null);

  const allNodes = result?.graph?.nodes ?? [];
  const nodes = useMemo(
    () => filterNodes(allNodes, { query, packageName, kind }),
    [allNodes, query, packageName, kind]);
  const edges = useMemo(
    () => edgesFor(nodes, result?.graph?.edges ?? []),
    [nodes, result]);
  const selected = allNodes.find(n => n.id === selectedId) ?? null;
  const selectedMethods = useMemo(
    () => (selected ? methodsOfType(result, selected.id) : []),
    [result, selected]);
  const deadIds = useMemo(() => deadIdsOf(result), [result]);

  async function runAnalysis(e) {
    e.preventDefault();
    if (!rootPath.trim() || analyzing) return;
    setAnalyzing(true);
    setError(null);
    try {
      const controller = new AbortController();
      const timeout = setTimeout(() => controller.abort(), 120_000);
      const res = await fetch('/api/analyze', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ rootPath: rootPath.trim() }),
        signal: controller.signal
      }).finally(() => clearTimeout(timeout));
      const text = await res.text();
      let data = null;
      try { data = JSON.parse(text); } catch { /* resposta não-JSON */ }
      if (!res.ok) {
        throw new Error(data?.error || `Falha na análise (HTTP ${res.status})`);
      }
      setResult(data);
      setIsDemo(false);
      setSelectedId(null);
      setQuery(''); setPackageName(''); setKind('');
    } catch (err) {
      setError(err.name === 'AbortError'
        ? 'A escavação demorou mais de 2 minutos e foi interrompida.'
        : err.message);
    } finally {
      setAnalyzing(false);
    }
  }

  function backToDemo() {
    setResult(DEMO_RESULT);
    setIsDemo(true);
    setSelectedId(null);
    setError(null);
  }

  return (
    <div className="app">
      <header className="app-header">
        <div className="strata" aria-hidden="true">
          <span /><span /><span /><span />
        </div>
        <div className="brand">
          <h1>ArchaCode</h1>
          <span className="tagline">arqueólogo de código-fonte Java</span>
        </div>
        <span className={`header-note ${isDemo ? 'is-demo' : ''}`}>
          {isDemo ? 'escavação demonstrativa' : `projeto ${result.projectId}`}
        </span>
      </header>

      <section className="panel dig-panel">
        <h2>Nova escavação</h2>
        <p className="sub">
          Informe o caminho local de um projeto Java. O backend lê o fonte (JavaParser),
          o bytecode compilado (ASM) e grava o mapa no Neo4j.
        </p>
        <form onSubmit={runAnalysis} className="dig-form">
          <div className="field">
            <label htmlFor="rootPath">Caminho do projeto</label>
            <input id="rootPath" type="text" value={rootPath}
              onChange={e => setRootPath(e.target.value)}
              placeholder="/home/dev/projetos/legado" autoComplete="off" />
          </div>
          <button className="btn" type="submit" disabled={analyzing || !rootPath.trim()}>
            {analyzing ? 'Escavando…' : 'Iniciar escavação'}
          </button>
          {!isDemo && (
            <button className="btn btn-ghost" type="button" onClick={backToDemo}>
              Voltar à demonstração
            </button>
          )}
        </form>
        {error && <p className="error" role="alert">{error}</p>}
        <p className="dig-meta">
          {formatNumber(result.filesParsed)}/{formatNumber(result.filesScanned)} arquivos analisados
          {result.parseFailureCount > 0 && ` · ${result.parseFailureCount} com falha de parse`}
          {result.truncated && ' · varredura truncada no limite de arquivos'}
          {` · ${formatNumber(result.ambiguousCalls)} chamadas ambíguas não ligadas`}
          {result.bytecode && ` · ${formatNumber(result.bytecode.classesScanned)} classes de bytecode`}
        </p>
      </section>

      <div className="stat-row">
        {statsFor(result).map(s => (
          <div className="stat" key={s.lbl}>
            <div className="num">{s.num}</div>
            <div className="lbl">{s.lbl}</div>
          </div>
        ))}
      </div>

      <div className="layout">
        <section className="panel graph-panel">
          <div className="panel-head">
            <div>
              <h2>Mapa do sítio</h2>
              <p className="sub">Tipos como artefatos; linhas cheias são chamadas, tracejadas são dependências.</p>
            </div>
            <div className="export-actions">
              <button type="button" className="chip"
                onClick={() => downloadText(`archacode-${result.projectId}.md`, reportMarkdown(result), 'text/markdown;charset=utf-8')}>
                Exportar Markdown
              </button>
              <button type="button" className="chip"
                onClick={() => downloadText(`archacode-${result.projectId}.json`, JSON.stringify(result, null, 2), 'application/json;charset=utf-8')}>
                Exportar JSON
              </button>
            </div>
          </div>
          <div className="filters">
            <div className="field">
              <label htmlFor="busca">Buscar tipo</label>
              <input id="busca" type="search" value={query}
                onChange={e => setQuery(e.target.value)} placeholder="OrderService" />
            </div>
            <div className="field">
              <label htmlFor="pacote">Pacote</label>
              <select id="pacote" value={packageName} onChange={e => setPackageName(e.target.value)}>
                <option value="">todos</option>
                {packagesOf(allNodes).map(p => <option key={p} value={p}>{p}</option>)}
              </select>
            </div>
            <div className="field">
              <label htmlFor="tipo">Tipo</label>
              <select id="tipo" value={kind} onChange={e => setKind(e.target.value)}>
                <option value="">todos</option>
                {kindsOf(allNodes).map(k => <option key={k} value={k}>{k}</option>)}
              </select>
            </div>
          </div>
          <GraphView nodes={nodes} edges={edges} selectedId={selectedId} onSelect={setSelectedId} />
          {selected && (
            <div className="type-detail">
              <code>{selected.fqcn}</code>
              <div className="type-meta">
                {selected.kind} · complexidade {selected.complexity} · {selected.lineCount} linhas
                · {selected.methodCount} métodos
                {selected.sourcePath && <> · <span className="mono">{selected.sourcePath}</span></>}
              </div>
              {selectedMethods.length > 0 && (
                <ul className="method-list">
                  {selectedMethods.map(m => (
                    <li key={m.id} className={deadIds.has(m.id) ? 'is-dead' : ''}>
                      <span className="mono">{m.signature}</span>
                      <span className="method-meta">
                        cx {m.complexity} · {m.lineCount} linhas · {m.visibility}
                        {m.entryPoint && ` · entrada (${m.entryReason ?? 'entry point'})`}
                        {deadIds.has(m.id) && ' · provável morto'}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
              {result.methodsTruncated && (
                <p className="sub">Lista de métodos truncada na resposta; o grafo está completo.</p>
              )}
            </div>
          )}
        </section>

        <aside className="side">
          <section className="panel">
            <h2>Achados da escavação</h2>
            <p className="sub">
              Sugestões por severidade
              {result.suggestionCount > (result.suggestions?.length ?? 0)
                && ` (mostrando ${result.suggestions.length} de ${result.suggestionCount})`}.
            </p>
            <FindingsPanel findings={result.suggestions} />
          </section>

          <section className="panel">
            <h2>Provável código morto</h2>
            <p className="sub">Sem caminho de chamadas desde um ponto de entrada. Confirme reflexão/API antes de remover.</p>
            {(result.deadMethods ?? []).length === 0
              ? <div className="empty"><strong>Nada enterrado</strong>Todo método é alcançável.</div>
              : (
                <ul className="plain-list">
                  {result.deadMethods.map(d => (
                    <li key={d.id}>
                      <span className="mono">{d.id}</span>
                      <span className={`badge ${d.confidence === 'alta' ? 'badge-high' : 'badge-med'}`}>
                        confiança {d.confidence}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
          </section>

          <section className="panel">
            <h2>Duplicações estruturais</h2>
            <p className="sub">Corpos idênticos com identificadores e literais abstraídos (clone tipo-2).</p>
            {(result.duplicates ?? []).length === 0
              ? <div className="empty"><strong>Sem clones</strong>Nenhum corpo repetido acima do limiar.</div>
              : (
                <ul className="plain-list">
                  {result.duplicates.map(g => (
                    <li key={g.fingerprint}>
                      <span className="mono">{g.locations.join(' × ')}</span>
                      <span className="method-meta">{g.statementCount} instruções</span>
                    </li>
                  ))}
                </ul>
              )}
          </section>

          {(result.parseFailures ?? []).length > 0 && (
            <section className="panel">
              <h2>Camadas ilegíveis</h2>
              <p className="sub">Arquivos que o parser não conseguiu ler — fora do mapa, nunca silenciosos.</p>
              <ul className="plain-list">
                {result.parseFailures.map(f => (
                  <li key={f.file}>
                    <span className="mono">{f.file}</span>
                    <span className="method-meta">{f.message}</span>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </aside>
      </div>

      <p className="footer-note">
        ArchaCode 1.1.0 — fonte com JavaParser, bytecode com ASM, grafo no Neo4j.
        Heurísticas são sinais de escavação, não sentença: confirme antes de demolir.
      </p>
    </div>
  );
}
