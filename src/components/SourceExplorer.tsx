import { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, Search } from 'lucide-react';
import type { ProjectFile } from 'virtual:turbodm-files';
import { classifyFileGroup, formatBytes } from '../utils/turbodmLogic';
import { downloadSingleFile } from '../utils/zipExporter';

interface SourceExplorerProps {
  files: ProjectFile[];
}

export function SourceExplorer({ files }: SourceExplorerProps) {
  const [query, setQuery] = useState('');
  const [selectedPath, setSelectedPath] = useState<string>(
    files.find((f) => f.path.endsWith('build-apk.yml'))?.path ?? files[0]?.path ?? ''
  );
  const [copied, setCopied] = useState(false);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return files;
    return files.filter(
      (f) => f.path.toLowerCase().includes(q) || f.content.toLowerCase().includes(q)
    );
  }, [files, query]);

  const grouped = useMemo(() => {
    const map = new Map<string, ProjectFile[]>();
    for (const file of filtered) {
      const group = classifyFileGroup(file.path);
      const list = map.get(group) ?? [];
      list.push(file);
      map.set(group, list);
    }
    return Array.from(map.entries());
  }, [filtered]);

  const duplicateNames = useMemo(() => {
    const counts = new Map<string, number>();
    for (const file of files) {
      const name = file.path.split('/').pop() ?? file.path;
      counts.set(name, (counts.get(name) ?? 0) + 1);
    }
    return new Set(
      Array.from(counts.entries())
        .filter(([, count]) => count > 1)
        .map(([name]) => name)
    );
  }, [files]);

  const activeFile = files.find((f) => f.path === selectedPath) ?? filtered[0] ?? null;

  const handleCopy = async () => {
    if (!activeFile) return;
    await navigator.clipboard.writeText(activeFile.content);
    setCopied(true);
    window.setTimeout(() => setCopied(false), 1800);
  };

  return (
    <div className="mx-auto flex w-full max-w-6xl flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white lg:h-[700px] lg:flex-row">
      {/* Sidebar Tree */}
      <aside className="flex w-full shrink-0 flex-col border-b border-slate-200 bg-slate-50 lg:w-80 lg:border-r lg:border-b-0">
        <div className="border-b border-slate-200 p-3">
          <div className="flex items-center gap-2 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5">
            <Search className="h-3.5 w-3.5 shrink-0 text-slate-400" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Filter files or code..."
              aria-label="Filter Android source files"
              className="w-full bg-transparent text-xs text-slate-900 outline-none placeholder:text-slate-400"
            />
          </div>
          <p className="mt-2 font-mono text-[11px] text-slate-500 tabular-nums">
            {filtered.length} of {files.length} files
          </p>
        </div>

        <div className="max-h-72 flex-1 space-y-4 overflow-y-auto p-3 lg:max-h-none">
          {grouped.length === 0 ? (
            <p className="px-2 py-4 text-xs text-slate-500">No files match &ldquo;{query}&rdquo;.</p>
          ) : (
            grouped.map(([group, groupFiles]) => (
              <div key={group} className="space-y-1">
                <p className="px-2 text-[11px] font-semibold text-slate-500">{group}</p>
                {groupFiles.map((file) => {
                  const baseName = file.path.split('/').pop() ?? file.path;
                  const parent = file.path.includes('/')
                    ? file.path.split('/').slice(-2, -1)[0]
                    : 'root';
                  const displayName = duplicateNames.has(baseName)
                    ? `${parent}/${baseName}`
                    : baseName;
                  const isActive = activeFile?.path === file.path;
                  return (
                    <button
                      key={file.path}
                      type="button"
                      onClick={() => setSelectedPath(file.path)}
                      className={`flex w-full items-center justify-between gap-2 rounded-lg px-2 py-1.5 text-left text-xs transition-colors ${
                        isActive
                          ? 'bg-sky-50 font-semibold text-sky-700'
                          : 'text-slate-700 hover:bg-slate-100'
                      }`}
                    >
                      <span className="flex min-w-0 items-center gap-1.5">
                        <FileCode2 className="h-3.5 w-3.5 shrink-0 opacity-70" />
                        <span className="truncate font-mono">{displayName}</span>
                      </span>
                      <span className="shrink-0 font-mono text-[10px] text-slate-400 tabular-nums">
                        {formatBytes(file.size)}
                      </span>
                    </button>
                  );
                })}
              </div>
            ))
          )}
        </div>
      </aside>

      {/* Code Viewer */}
      <section className="flex min-w-0 flex-1 flex-col">
        {activeFile ? (
          <>
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 px-4 py-3">
              <div className="min-w-0">
                <p className="truncate font-mono text-xs font-semibold text-slate-900">
                  {activeFile.path}
                </p>
                <p className="font-mono text-[11px] text-slate-500 tabular-nums">
                  {activeFile.content.split('\n').length} lines · {formatBytes(activeFile.size)}
                </p>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                <button
                  type="button"
                  onClick={handleCopy}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 whitespace-nowrap"
                >
                  {copied ? <Check className="h-3.5 w-3.5 text-emerald-600" /> : <Copy className="h-3.5 w-3.5" />}
                  {copied ? 'Copied' : 'Copy'}
                </button>
                <button
                  type="button"
                  onClick={() => downloadSingleFile(activeFile)}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 whitespace-nowrap"
                >
                  <Download className="h-3.5 w-3.5" />
                  Save file
                </button>
              </div>
            </div>

            <div className="flex-1 overflow-auto bg-[#0B1120] p-4">
              <pre className="font-mono text-xs leading-relaxed text-slate-200">
                <code>{activeFile.content}</code>
              </pre>
            </div>
          </>
        ) : (
          <div className="flex flex-1 items-center justify-center p-8 text-sm text-slate-500">
            Select a file from the project tree to inspect its full source code.
          </div>
        )}
      </section>
    </div>
  );
}
