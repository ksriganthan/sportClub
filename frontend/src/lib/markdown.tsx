import { Fragment, type ReactNode } from 'react';

/**
 * Minimales Markdown für Agent-Antworten: **fett**, Aufzählungen mit "-" und Absätze.
 * Rendert ausschliesslich React-Elemente (kein innerHTML), damit Modellausgaben kein HTML einschleusen.
 */
export function renderMarkdown(text: string): ReactNode {
  const lines = text.split(/\r?\n/);
  const blocks: ReactNode[] = [];
  let list: string[] = [];

  const flushList = () => {
    if (list.length) {
      blocks.push(<ul key={`ul-${blocks.length}`}>{list.map((l, i) => <li key={i}>{inline(l)}</li>)}</ul>);
      list = [];
    }
  };

  lines.forEach((line, i) => {
    const item = /^\s*[-*]\s+(.*)$/.exec(line);
    if (item) {
      list.push(item[1]);
      return;
    }
    flushList();
    if (line.trim()) blocks.push(<p key={`p-${i}`}>{inline(line)}</p>);
  });
  flushList();
  return <>{blocks}</>;
}

function inline(text: string): ReactNode {
  return text.split(/(\*\*[^*]+\*\*)/g).map((part, i) =>
    part.startsWith('**') && part.endsWith('**') && part.length > 4
      ? <strong key={i}>{part.slice(2, -2)}</strong>
      : <Fragment key={i}>{part}</Fragment>
  );
}
