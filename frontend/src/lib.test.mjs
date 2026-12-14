import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  severityOf, formatNumber, statsFor, packagesOf, filterNodes, edgesFor,
  methodsOfType, reportMarkdown
} from './lib.js';
import { DEMO_RESULT } from './demo.js';

test('severityOf cai para média em valor desconhecido (sem quebrar a tela)', () => {
  assert.equal(severityOf({ severity: 'high' }).label, 'alta');
  assert.equal(severityOf({ severity: 'urgentissima' }).label, 'média');
  assert.equal(severityOf(null).label, 'média');
  assert.equal(severityOf({}).label, 'média');
});

test('formatNumber usa pt-BR e tolera ausência', () => {
  assert.equal(formatNumber(12345), '12.345');
  assert.equal(formatNumber(null), '—');
  assert.equal(formatNumber(undefined), '—');
});

test('statsFor reflete os contadores da escavação', () => {
  const stats = statsFor(DEMO_RESULT);
  assert.equal(stats.length, 6);
  assert.equal(stats[0].num, '8');
  assert.match(stats[5].lbl, /dívida/);
});

test('filterNodes combina busca, pacote e tipo', () => {
  const nodes = DEMO_RESULT.graph.nodes;
  assert.equal(filterNodes(nodes, {}).length, nodes.length);
  assert.equal(filterNodes(nodes, { query: 'legacy' }).length, 1);
  assert.equal(filterNodes(nodes, { packageName: 'com.acme.order' }).length, 4);
  assert.equal(filterNodes(nodes, { kind: 'interface' }).length, 2);
  assert.equal(filterNodes(nodes, { query: 'order', kind: 'record' }).length, 1);
  assert.equal(filterNodes(nodes, { query: 'nada-aqui' }).length, 0);
});

test('edgesFor só mantém arestas entre nós visíveis', () => {
  const nodes = filterNodes(DEMO_RESULT.graph.nodes, { packageName: 'com.acme.order' });
  const edges = edgesFor(nodes, DEMO_RESULT.graph.edges);
  const ids = new Set(nodes.map(n => n.id));
  assert.ok(edges.every(e => ids.has(e.source) && ids.has(e.target)));
  assert.ok(edges.length < DEMO_RESULT.graph.edges.length);
});

test('packagesOf lista pacotes únicos ordenados', () => {
  assert.deepEqual(packagesOf(DEMO_RESULT.graph.nodes),
    ['com.acme.billing', 'com.acme.order', 'com.acme.util']);
});

test('methodsOfType ordena por complexidade', () => {
  const methods = methodsOfType(DEMO_RESULT, 'com.acme.order.OrderService');
  assert.equal(methods[0].name, 'processarPedido');
  assert.ok(methods.every(m => m.typeId === 'com.acme.order.OrderService'));
});

test('reportMarkdown inclui mortos, duplicações e o aviso de heurística', () => {
  const md = reportMarkdown(DEMO_RESULT);
  assert.match(md, /# ArchaCode/);
  assert.match(md, /exportarCsvLegado/);
  assert.match(md, /Duplicações estruturais \(1\)/);
  assert.match(md, /heurísticas/);
  assert.equal(reportMarkdown(null), '');
});

test('demo é coerente: mortos existem nos nós e contadores batem', () => {
  const nodeIds = new Set(DEMO_RESULT.graph.nodes.map(n => n.id));
  for (const e of DEMO_RESULT.graph.edges) {
    assert.ok(nodeIds.has(e.source) && nodeIds.has(e.target), JSON.stringify(e));
  }
  assert.equal(DEMO_RESULT.typeCount, DEMO_RESULT.graph.nodes.length);
  assert.equal(DEMO_RESULT.deadMethodCount, DEMO_RESULT.deadMethods.length);
  assert.equal(DEMO_RESULT.duplicateGroups, DEMO_RESULT.duplicates.length);
});
