// Lógica pura da interface (testável sem DOM).

export const SEVERITIES = {
  high: { label: 'alta', cls: 'badge-high' },
  med: { label: 'média', cls: 'badge-med' },
  low: { label: 'baixa', cls: 'badge-low' }
};

export function severityOf(finding) {
  return SEVERITIES[finding?.severity] ?? SEVERITIES.med;
}

export function formatNumber(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '—';
  return Number(value).toLocaleString('pt-BR');
}

export function statsFor(result) {
  if (!result) return [];
  return [
    { num: formatNumber(result.typeCount), lbl: 'tipos escavados' },
    { num: formatNumber(result.methodCount), lbl: 'métodos e construtores' },
    { num: formatNumber(result.callCount), lbl: 'chamadas resolvidas' },
    { num: formatNumber(result.deadMethodCount), lbl: 'provável código morto' },
    { num: formatNumber(result.duplicateGroups), lbl: 'grupos duplicados' },
    { num: formatNumber(Math.round(result.report?.debtScore ?? 0)), lbl: 'índice de dívida (0–100)' }
  ];
}

export function packagesOf(nodes) {
  return [...new Set((nodes ?? []).map(n => n.packageName).filter(Boolean))].sort();
}

export function kindsOf(nodes) {
  return [...new Set((nodes ?? []).map(n => n.kind).filter(Boolean))].sort();
}

export function filterNodes(nodes, { query = '', packageName = '', kind = '' } = {}) {
  const q = query.trim().toLowerCase();
  return (nodes ?? []).filter(n => {
    if (packageName && n.packageName !== packageName) return false;
    if (kind && n.kind !== kind) return false;
    if (q && !`${n.fqcn} ${n.name}`.toLowerCase().includes(q)) return false;
    return true;
  });
}

export function edgesFor(nodes, edges) {
  const ids = new Set((nodes ?? []).map(n => n.id));
  return (edges ?? []).filter(e => ids.has(e.source) && ids.has(e.target));
}

export function methodsOfType(result, typeId) {
  return (result?.methods ?? [])
    .filter(m => m.typeId === typeId)
    .sort((a, b) => b.complexity - a.complexity || a.signature.localeCompare(b.signature));
}

export function deadIdsOf(result) {
  return new Set((result?.deadMethods ?? []).map(d => d.id));
}

const KIND_LABELS = {
  chamada: 'chamada',
  import: 'import',
  heranca: 'herança',
  campo: 'campo',
  parametro: 'parâmetro',
  retorno: 'retorno',
  criacao: 'criação'
};

export function edgeKindLabel(kind) {
  return KIND_LABELS[kind] ?? kind ?? 'dependência';
}

export function reportMarkdown(result) {
  if (!result) return '';
  const lines = [];
  lines.push(`# ArchaCode — escavação de ${result.projectName ?? result.projectId}`);
  lines.push('');
  lines.push(`- Projeto: \`${result.projectId}\``);
  if (result.rootPath) lines.push(`- Caminho: \`${result.rootPath}\``);
  lines.push(`- Tipos: ${result.typeCount} · Métodos: ${result.methodCount} · Chamadas resolvidas: ${result.callCount}`);
  lines.push(`- Arquivos: ${result.filesParsed}/${result.filesScanned} analisados`
    + (result.parseFailureCount ? ` (${result.parseFailureCount} com falha de parse)` : ''));
  lines.push(`- Índice de dívida: ${result.report?.debtScore ?? '—'} (complexidade média ${result.report?.averageComplexity ?? '—'}, pico ${result.report?.maxComplexity ?? '—'})`);
  lines.push('');
  lines.push('## Pontos quentes');
  for (const h of result.report?.hotspots ?? []) {
    lines.push(`- \`${h.fqcn}\` — complexidade ${h.complexity}, ${h.lineCount} linhas, ${h.methodCount} métodos`);
  }
  lines.push('');
  lines.push(`## Provável código morto (${result.deadMethodCount})`);
  for (const d of result.deadMethods ?? []) {
    lines.push(`- \`${d.id}\` (confiança ${d.confidence})`);
  }
  lines.push('');
  lines.push(`## Duplicações estruturais (${result.duplicateGroups})`);
  for (const g of result.duplicates ?? []) {
    lines.push(`- ${g.locations.map(l => `\`${l}\``).join(' × ')} (${g.statementCount} instruções)`);
  }
  lines.push('');
  lines.push('## Sugestões');
  for (const s of result.suggestions ?? []) {
    lines.push(`- [${severityOf(s).label}] \`${s.target}\` — ${s.message}`);
  }
  if (result.bytecode) {
    lines.push('');
    lines.push('## Bytecode (ASM)');
    lines.push(`- Classes varridas: ${result.bytecode.classesScanned} · dependências internas: ${result.bytecode.dependencies?.length ?? 0} · referências externas: ${result.bytecode.externalReferences}`);
  }
  lines.push('');
  lines.push('_Gerado pelo ArchaCode. Código morto e duplicação são heurísticas: confirme API pública, reflexão e framework antes de remover._');
  return lines.join('\n');
}

export function downloadText(filename, text, type = 'text/plain;charset=utf-8') {
  const blob = new Blob([text], { type });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}
