import { useState } from 'react';
import { Download } from 'lucide-react';
import { TURBODM_FILES } from 'virtual:turbodm-files';
import { AndroidDevicePreview } from './components/AndroidDevicePreview';
import { BuildGuideView } from './components/BuildGuideView';
import { SourceExplorer } from './components/SourceExplorer';
import { downloadProjectZip } from './utils/zipExporter';

type StudioTab = 'preview' | 'source' | 'guide';

export default function App() {
  const [activeTab, setActiveTab] = useState<StudioTab>('preview');
  const [isExporting, setIsExporting] = useState(false);

  const handleDownloadZip = async () => {
    setIsExporting(true);
    try {
      await downloadProjectZip(TURBODM_FILES, 'TurboDM-android.zip');
    } finally {
      setIsExporting(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#F8FAFC] text-[#0F172A]">
      {/* Strict 3-Zone Top Bar */}
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-2 px-3 py-3 sm:gap-8 sm:px-8 sm:py-3.5">
          <a
            href="#preview"
            onClick={(e) => {
              e.preventDefault();
              setActiveTab('preview');
            }}
            className="text-base sm:text-lg font-bold tracking-tight text-slate-900 whitespace-nowrap shrink-0"
          >
            TurboDM
          </a>

          <nav className="flex items-center gap-3 sm:gap-7 text-xs sm:text-sm font-medium text-slate-600" aria-label="Workspace navigation">
            {(
              [
                ['preview', 'Preview'],
                ['source', 'Source'],
                ['guide', 'Guide'],
              ] as const
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setActiveTab(key)}
                className={`border-b-2 py-1 whitespace-nowrap shrink-0 transition-colors ${
                  activeTab === key
                    ? 'border-sky-600 text-slate-900'
                    : 'border-transparent hover:text-slate-900'
                }`}
              >
                {label}
              </button>
            ))}
          </nav>

          <button
            type="button"
            onClick={handleDownloadZip}
            disabled={isExporting}
            aria-label="Download TurboDM Android project ZIP"
            className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3 py-1.5 sm:px-4 sm:py-2 text-xs font-semibold text-white transition-colors hover:bg-slate-800 disabled:opacity-60 whitespace-nowrap shrink-0"
          >
            <Download className="h-3.5 w-3.5" />
            <span>{isExporting ? 'Packing...' : <><span className="hidden sm:inline">Download </span>ZIP</>}</span>
          </button>
        </div>
      </header>

      <main className="px-5 py-8 sm:px-8 sm:py-10">
        {activeTab === 'preview' && <AndroidDevicePreview />}
        {activeTab === 'source' && <SourceExplorer files={TURBODM_FILES} />}
        {activeTab === 'guide' && (
          <BuildGuideView totalFiles={TURBODM_FILES.length} onDownloadZip={handleDownloadZip} />
        )}
      </main>

      <footer className="border-t border-slate-200 px-5 py-6 sm:px-8">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
          <span>TurboDM Native Android Project · Kotlin &amp; Jetpack Compose</span>
          <span className="font-mono tabular-nums">{TURBODM_FILES.length} files included in ZIP</span>
        </div>
      </footer>
    </div>
  );
}
