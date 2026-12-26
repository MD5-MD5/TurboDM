import { useEffect, useMemo, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Bookmark,
  Check,
  Download,
  FileArchive,
  FileText,
  Film,
  FolderOpen,
  Globe,
  Home,
  Music,
  Pause,
  Play,
  RotateCcw,
  Settings,
  Shield,
  Smartphone,
  Trash2,
  X,
  Zap,
} from 'lucide-react';
import {
  advanceDownloadTick,
  createChunkPlan,
  detectCategory,
  formatBytes,
  formatEta,
  formatSpeed,
  resolveAddressOrSearch,
  type DownloadCategory,
  type SimBookmark,
  type SimDownload,
  type SimSettings,
} from '../utils/turbodmLogic';

interface SampleLink {
  id: string;
  label: string;
  fileName: string;
  url: string;
  sizeBytes: number;
  supportsRanges: boolean;
  host: string;
  note: string;
}

const SAMPLE_LINKS: SampleLink[] = [
  {
    id: 'l1',
    label: 'Blender Short Film (4K MP4)',
    fileName: 'big_buck_bunny_4k.mp4',
    url: 'https://cdn.example.org/videos/big_buck_bunny_4k.mp4',
    sizeBytes: 248 * 1024 * 1024,
    supportsRanges: true,
    host: 'cdn.example.org',
    note: 'Accept-Ranges: bytes · 248 MB',
  },
  {
    id: 'l2',
    label: 'TurboDM Sample Release APK',
    fileName: 'TurboDM-v1.0.1-debug.apk',
    url: 'https://releases.example.org/turbodm/TurboDM-v1.0.1-debug.apk',
    sizeBytes: 18 * 1024 * 1024,
    supportsRanges: true,
    host: 'releases.example.org',
    note: 'Accept-Ranges: bytes · 18 MB',
  },
  {
    id: 'l3',
    label: 'Ubuntu Server Archive (TAR.GZ)',
    fileName: 'ubuntu-24.04-netboot.tar.gz',
    url: 'https://mirror.example.org/isos/ubuntu-24.04-netboot.tar.gz',
    sizeBytes: 142 * 1024 * 1024,
    supportsRanges: true,
    host: 'mirror.example.org',
    note: 'Accept-Ranges: bytes · 142 MB',
  },
  {
    id: 'l4',
    label: 'Studio Master Audio (FLAC)',
    fileName: 'northern_lights_master.flac',
    url: 'https://audio.example.org/masters/northern_lights_master.flac',
    sizeBytes: 42 * 1024 * 1024,
    supportsRanges: true,
    host: 'audio.example.org',
    note: 'Accept-Ranges: bytes · 42 MB',
  },
  {
    id: 'l5',
    label: 'Jetpack Compose Field Guide (PDF)',
    fileName: 'compose_architecture_guide.pdf',
    url: 'https://docs.example.org/android/compose_architecture_guide.pdf',
    sizeBytes: 12 * 1024 * 1024,
    supportsRanges: false,
    host: 'docs.example.org',
    note: 'No byte ranges · Auto single-stream fallback',
  },
];

interface CapturePrompt {
  url: string;
  fileName: string;
  totalBytes: number;
  supportsRanges: boolean;
  connections: number;
}

const INITIAL_DOWNLOADS: SimDownload[] = [
  {
    id: 'seed-1',
    fileName: 'kotlin_conf_keynote_2026.mp4',
    url: 'https://cdn.example.org/videos/kotlin_conf_keynote_2026.mp4',
    category: 'Videos',
    totalBytes: 186 * 1024 * 1024,
    downloadedBytes: Math.floor(186 * 1024 * 1024 * 0.42),
    connections: 16,
    supportsRanges: true,
    status: 'downloading',
    speedBytesPerSec: 16.4 * 1024 * 1024,
    chunks: createChunkPlan(186 * 1024 * 1024, 16, 0.42),
    createdAt: Date.now() - 25000,
  },
  {
    id: 'seed-2',
    fileName: 'gradle-8.11.1-all.zip',
    url: 'https://mirror.example.org/gradle/gradle-8.11.1-all.zip',
    category: 'Archives',
    totalBytes: 198 * 1024 * 1024,
    downloadedBytes: Math.floor(198 * 1024 * 1024 * 0.61),
    connections: 24,
    supportsRanges: true,
    status: 'paused',
    speedBytesPerSec: 0,
    chunks: createChunkPlan(198 * 1024 * 1024, 24, 0.61),
    createdAt: Date.now() - 90000,
  },
  {
    id: 'seed-3',
    fileName: 'material3_spec_reference.pdf',
    url: 'https://docs.example.org/material3_spec_reference.pdf',
    category: 'Documents',
    totalBytes: 14 * 1024 * 1024,
    downloadedBytes: 14 * 1024 * 1024,
    connections: 8,
    supportsRanges: true,
    status: 'completed',
    speedBytesPerSec: 0,
    chunks: createChunkPlan(14 * 1024 * 1024, 8, 1),
    createdAt: Date.now() - 240000,
  },
];

const INITIAL_BOOKMARKS: SimBookmark[] = [
  { id: 'b1', title: 'Android Releases Hub', url: 'https://releases.example.org/turbodm' },
  { id: 'b2', title: 'Open Media Mirror', url: 'https://cdn.example.org/videos' },
];

function categoryIcon(category: DownloadCategory) {
  switch (category) {
    case 'Videos':
      return Film;
    case 'Music':
      return Music;
    case 'APKs':
      return Smartphone;
    case 'Documents':
      return FileText;
    case 'Archives':
      return FileArchive;
    default:
      return FolderOpen;
  }
}

export function AndroidDevicePreview() {
  const [activeTab, setActiveTab] = useState<'browser' | 'downloads'>('browser');
  const [showSettings, setShowSettings] = useState(false);
  const [dlFilter, setDlFilter] = useState<'downloading' | 'paused' | 'queued' | 'completed'>('downloading');
  const [addressInput, setAddressInput] = useState('https://hub.example.org/downloads');
  const [currentUrl, setCurrentUrl] = useState('https://hub.example.org/downloads');
  const [blockedCount, setBlockedCount] = useState(3);
  const [popupNotice, setPopupNotice] = useState<string | null>(null);
  const [showBookmarks, setShowBookmarks] = useState(false);
  const [bookmarks, setBookmarks] = useState<SimBookmark[]>(INITIAL_BOOKMARKS);
  const [capturePrompt, setCapturePrompt] = useState<CapturePrompt | null>(null);
  const [downloads, setDownloads] = useState<SimDownload[]>(INITIAL_DOWNLOADS);
  const [settings, setSettings] = useState<SimSettings>({
    defaultConnections: 16,
    maxSimultaneousDownloads: 2,
    wifiOnly: false,
    speedLimitKbPerSec: 0,
    popupBlockerEnabled: true,
    themeMode: 'dark',
  });

  // Live simulation loop for active downloads
  useEffect(() => {
    const timer = window.setInterval(() => {
      setDownloads((prev) => {
        const activeCount = prev.filter((d) => d.status === 'downloading').length;
        if (activeCount === 0) return prev;

        const next = prev.map((d) =>
          d.status === 'downloading'
            ? advanceDownloadTick(d, 0.35, settings.speedLimitKbPerSec, activeCount)
            : d
        );

        // Promote queued items if slots opened up
        let runningNow = next.filter((d) => d.status === 'downloading').length;
        return next.map((d) => {
          if (d.status === 'queued' && runningNow < settings.maxSimultaneousDownloads) {
            runningNow += 1;
            return { ...d, status: 'downloading' };
          }
          return d;
        });
      });
    }, 350);

    return () => window.clearInterval(timer);
  }, [settings.maxSimultaneousDownloads, settings.speedLimitKbPerSec]);

  const activeItems = useMemo(() => downloads.filter((d) => d.status === 'downloading'), [downloads]);
  const pausedItems = useMemo(() => downloads.filter((d) => d.status === 'paused'), [downloads]);
  const queuedItems = useMemo(() => downloads.filter((d) => d.status === 'queued'), [downloads]);
  const completedItems = useMemo(() => downloads.filter((d) => d.status === 'completed'), [downloads]);

  const filteredDownloads =
    dlFilter === 'downloading'
      ? activeItems
      : dlFilter === 'paused'
        ? pausedItems
        : dlFilter === 'queued'
          ? queuedItems
          : completedItems;

  const totalSpeed = activeItems.reduce((sum, d) => sum + d.speedBytesPerSec, 0);
  const totalActiveThreads = activeItems.reduce(
    (sum, d) => sum + (d.supportsRanges ? d.chunks.filter((c) => !c.completed).length : 1),
    0
  );

  const isLight = settings.themeMode === 'light';
  const isAmoled = settings.themeMode === 'amoled';

  const phonePalette = isLight
    ? {
        bg: 'bg-[#F8FAFC]',
        surface: 'bg-white',
        surfaceAlt: 'bg-[#F1F5F9]',
        text: 'text-[#0F172A]',
        muted: 'text-[#64748B]',
        border: 'border-[#E2E8F0]',
        accentText: 'text-[#0284C7]',
        accentBg: 'bg-[#0284C7]',
        track: 'bg-[#E2E8F0]',
      }
    : isAmoled
      ? {
          bg: 'bg-black',
          surface: 'bg-[#0B0E14]',
          surfaceAlt: 'bg-[#141923]',
          text: 'text-[#F8FAFC]',
          muted: 'text-[#94A3B8]',
          border: 'border-[#1C2331]',
          accentText: 'text-[#38BDF8]',
          accentBg: 'bg-[#0284C7]',
          track: 'bg-[#1E293B]',
        }
      : {
          bg: 'bg-[#0F172A]',
          surface: 'bg-[#1E293B]',
          surfaceAlt: 'bg-[#273449]',
          text: 'text-[#F1F5F9]',
          muted: 'text-[#94A3B8]',
          border: 'border-[#334155]',
          accentText: 'text-[#38BDF8]',
          accentBg: 'bg-[#0284C7]',
          track: 'bg-[#334155]',
        };

  const openCaptureForSample = (sample: SampleLink) => {
    setCapturePrompt({
      url: sample.url,
      fileName: sample.fileName,
      totalBytes: sample.sizeBytes,
      supportsRanges: sample.supportsRanges,
      connections: sample.supportsRanges ? settings.defaultConnections : 1,
    });
  };

  const handleStartCaptured = () => {
    if (!capturePrompt) return;
    const effectiveConnections = capturePrompt.supportsRanges ? capturePrompt.connections : 1;
    const shouldQueue = activeItems.length >= settings.maxSimultaneousDownloads;
    const newItem: SimDownload = {
      id: `dl-${Date.now()}`,
      fileName: capturePrompt.fileName.trim() || 'download.bin',
      url: capturePrompt.url,
      category: detectCategory(capturePrompt.fileName),
      totalBytes: capturePrompt.totalBytes,
      downloadedBytes: 0,
      connections: effectiveConnections,
      supportsRanges: capturePrompt.supportsRanges,
      status: shouldQueue ? 'queued' : 'downloading',
      speedBytesPerSec: 0,
      chunks: createChunkPlan(capturePrompt.totalBytes, effectiveConnections, 0),
      createdAt: Date.now(),
    };
    setDownloads((prev) => [newItem, ...prev]);
    setCapturePrompt(null);
    setActiveTab('downloads');
    setDlFilter(shouldQueue ? 'queued' : 'downloading');
  };

  const handleTestPopup = () => {
    if (settings.popupBlockerEnabled) {
      setBlockedCount((c) => c + 1);
      setPopupNotice('Blocked ad popup redirect to popads.net');
      window.setTimeout(() => setPopupNotice(null), 2600);
    } else {
      setPopupNotice('Popup allowed (blocker is turned off in Settings)');
      window.setTimeout(() => setPopupNotice(null), 2600);
    }
  };

  const handleNavigate = (e: React.FormEvent) => {
    e.preventDefault();
    const resolved = resolveAddressOrSearch(addressInput);
    if (!resolved) return;
    setCurrentUrl(resolved);
    setAddressInput(resolved);
  };

  const isBookmarked = bookmarks.some((b) => b.url === currentUrl);
  const toggleBookmark = () => {
    if (isBookmarked) {
      setBookmarks((prev) => prev.filter((b) => b.url !== currentUrl));
    } else {
      setBookmarks((prev) => [
        { id: `bm-${Date.now()}`, title: currentUrl.replace(/^https?:\/\//, '').slice(0, 28), url: currentUrl },
        ...prev,
      ]);
    }
  };

  const updateDownloadStatus = (id: string, nextStatus: SimDownload['status']) => {
    setDownloads((prev) =>
      prev.map((d) =>
        d.id === id
          ? { ...d, status: nextStatus, speedBytesPerSec: nextStatus === 'downloading' ? d.speedBytesPerSec : 0 }
          : d
      )
    );
  };

  const deleteDownload = (id: string) => {
    setDownloads((prev) => prev.filter((d) => d.id !== id));
  };

  return (
    <div className="mx-auto grid w-full max-w-6xl grid-cols-1 items-start gap-10 lg:grid-cols-[1fr_410px]">
      {/* Left Narrative & Quick Actions Column */}
      <div className="space-y-8 pt-2">
        <div className="space-y-4">
          <p className="text-xs font-medium text-slate-500">
            Kotlin 2.0.21 · Jetpack Compose · Material 3 · Room · SDK 35
          </p>
          <h1
            className="text-slate-900 text-balance font-bold tracking-tight"
            style={{ fontSize: 'clamp(2rem, 3.6vw, 3rem)', lineHeight: 1.12 }}
          >
            TurboDM Android, ready to push and build automatically.
          </h1>
          <p className="max-w-xl text-base leading-relaxed text-slate-600">
            Every Gradle script, Room entity, 32-connection byte-range engine, WebView capture
            interceptor, Android 14/15/16 foreground service, and GitHub Actions APK release
            workflow is bundled in full. Test the two-tab Material 3 workflow right here before
            pushing to GitHub.
          </p>
        </div>

        {/* Key Specs Strip */}
        <div className="grid grid-cols-2 gap-6 border-y border-slate-200 py-5 sm:grid-cols-4">
          <div>
            <p className="font-mono text-2xl font-semibold text-slate-900 tabular-nums">32</p>
            <p className="mt-1 text-xs text-slate-500">Max byte-range threads</p>
          </div>
          <div>
            <p className="font-mono text-2xl font-semibold text-slate-900 tabular-nums">API 35</p>
            <p className="mt-1 text-xs text-slate-500">Compile &amp; target SDK</p>
          </div>
          <div>
            <p className="font-mono text-2xl font-semibold text-slate-900 tabular-nums">2 Tabs</p>
            <p className="mt-1 text-xs text-slate-500">Browser &amp; Downloads</p>
          </div>
          <div>
            <p className="font-mono text-2xl font-semibold text-slate-900 tabular-nums">0 Setup</p>
            <p className="mt-1 text-xs text-slate-500">GitHub Actions APK</p>
          </div>
        </div>

        {/* Interactive Feature Highlights */}
        <div className="space-y-4">
          <h2 className="text-sm font-semibold text-slate-900">Try inside the interactive device</h2>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <button
              type="button"
              onClick={() => {
                setShowSettings(false);
                setActiveTab('browser');
                openCaptureForSample(SAMPLE_LINKS[0]);
              }}
              className="flex flex-col items-start rounded-xl border border-slate-200 bg-white p-4 text-left transition-colors hover:border-sky-300"
            >
              <span className="text-sm font-semibold text-slate-900">Simulate auto-capture</span>
              <span className="mt-1 text-xs text-slate-500">
                Opens the 1–32 connections bottom sheet with probed size and folder sorting.
              </span>
            </button>
            <button
              type="button"
              onClick={() => {
                setShowSettings(false);
                setActiveTab('downloads');
                setDlFilter('downloading');
              }}
              className="flex flex-col items-start rounded-xl border border-slate-200 bg-white p-4 text-left transition-colors hover:border-sky-300"
            >
              <span className="text-sm font-semibold text-slate-900">Inspect parallel chunks</span>
              <span className="mt-1 text-xs text-slate-500">
                Watch live byte-range segments fill independently with Pause &amp; Resume.
              </span>
            </button>
            <button
              type="button"
              onClick={() => {
                setShowSettings(false);
                setActiveTab('browser');
                handleTestPopup();
              }}
              className="flex flex-col items-start rounded-xl border border-slate-200 bg-white p-4 text-left transition-colors hover:border-sky-300"
            >
              <span className="text-sm font-semibold text-slate-900">Test popup blocker</span>
              <span className="mt-1 text-xs text-slate-500">
                Verify ad-redirect traps are dropped while real download URLs pass through.
              </span>
            </button>
            <button
              type="button"
              onClick={() => setShowSettings(true)}
              className="flex flex-col items-start rounded-xl border border-slate-200 bg-white p-4 text-left transition-colors hover:border-sky-300"
            >
              <span className="text-sm font-semibold text-slate-900">Toggle AMOLED &amp; limits</span>
              <span className="mt-1 text-xs text-slate-500">
                Switch Light, Dark, or true AMOLED theme and adjust thread/speed defaults.
              </span>
            </button>
          </div>
        </div>

        {/* Auto-Sorted Folder Map */}
        <div className="space-y-2 border-t border-slate-200 pt-5">
          <h3 className="text-xs font-semibold text-slate-700">
            Auto-sorted public MediaStore destination
          </h3>
          <p className="font-mono text-xs text-slate-500">
            Downloads/TurboDM/ &#123; Videos · Music · APKs · Documents · Archives · Other &#125;
          </p>
        </div>
      </div>

      {/* Right Interactive Android Phone Frame */}
      <div className="mx-auto w-full max-w-[390px]">
        <div
          className={`relative flex h-[740px] w-full flex-col overflow-hidden rounded-[36px] border-[8px] border-slate-900 shadow-xl ${phonePalette.bg} ${phonePalette.text}`}
          data-testid="android-device-frame"
          data-theme={settings.themeMode}
        >
          {/* Status Bar */}
          <div className={`flex shrink-0 items-center justify-between px-5 pt-2.5 pb-1.5 text-[11px] font-medium ${phonePalette.surface} ${phonePalette.muted}`}>
            <span className="font-mono tabular-nums">9:41</span>
            <div className="h-3.5 w-16 rounded-full bg-slate-900" aria-hidden="true" />
            <span className="font-mono tabular-nums">
              {activeItems.length > 0 ? `${formatSpeed(totalSpeed)}` : '5G'}
            </span>
          </div>

          {/* Main Screen Body */}
          <div className="relative flex flex-1 flex-col overflow-hidden">
            {/* Settings Overlay */}
            {showSettings ? (
              <div className="flex flex-1 flex-col overflow-hidden">
                <div className={`flex items-center gap-3 border-b px-4 py-3 ${phonePalette.surface} ${phonePalette.border}`}>
                  <button
                    type="button"
                    aria-label="Back from settings"
                    onClick={() => setShowSettings(false)}
                    className={`rounded-lg p-1.5 transition-colors hover:opacity-80 ${phonePalette.text}`}
                  >
                    <ArrowLeft className="h-5 w-5" />
                  </button>
                  <span className="text-base font-semibold">Settings</span>
                </div>

                <div className="flex-1 space-y-5 overflow-y-auto px-4 py-4 text-xs">
                  <div className="space-y-3">
                    <p className={`font-semibold ${phonePalette.accentText}`}>Download Engine</p>

                    <div className="space-y-1.5">
                      <div className="flex items-center justify-between">
                        <label htmlFor="sim-default-conn">Default connections</label>
                        <span className={`font-mono font-semibold tabular-nums ${phonePalette.accentText}`}>
                          {settings.defaultConnections} threads
                        </span>
                      </div>
                      <input
                        id="sim-default-conn"
                        type="range"
                        min={1}
                        max={32}
                        value={settings.defaultConnections}
                        onChange={(e) =>
                          setSettings((s) => ({ ...s, defaultConnections: Number(e.target.value) }))
                        }
                        className={`turbo-slider w-full ${phonePalette.track}`}
                      />
                    </div>

                    <div className="space-y-1.5">
                      <div className="flex items-center justify-between">
                        <label htmlFor="sim-max-sim">Max simultaneous</label>
                        <span className={`font-mono font-semibold tabular-nums ${phonePalette.accentText}`}>
                          {settings.maxSimultaneousDownloads} active
                        </span>
                      </div>
                      <input
                        id="sim-max-sim"
                        type="range"
                        min={1}
                        max={5}
                        value={settings.maxSimultaneousDownloads}
                        onChange={(e) =>
                          setSettings((s) => ({ ...s, maxSimultaneousDownloads: Number(e.target.value) }))
                        }
                        className={`turbo-slider w-full ${phonePalette.track}`}
                      />
                    </div>

                    <div className="flex items-center justify-between py-1">
                      <div>
                        <p className="font-medium">Wi-Fi only mode</p>
                        <p className={`text-[11px] ${phonePalette.muted}`}>Pause automatically on mobile data</p>
                      </div>
                      <button
                        type="button"
                        role="switch"
                        aria-checked={settings.wifiOnly}
                        aria-label="Wi-Fi only mode"
                        onClick={() => setSettings((s) => ({ ...s, wifiOnly: !s.wifiOnly }))}
                        className={`relative h-6 w-11 rounded-full transition-colors ${
                          settings.wifiOnly ? phonePalette.accentBg : phonePalette.track
                        }`}
                      >
                        <span
                          className={`absolute top-0.5 h-5 w-5 rounded-full bg-white transition-transform ${
                            settings.wifiOnly ? 'left-[22px]' : 'left-0.5'
                          }`}
                        />
                      </button>
                    </div>

                    <div className="space-y-2">
                      <div className="flex items-center justify-between">
                        <span>Speed limiter</span>
                        <span className={`font-mono font-semibold tabular-nums ${phonePalette.accentText}`}>
                          {settings.speedLimitKbPerSec === 0
                            ? 'Unlimited'
                            : settings.speedLimitKbPerSec >= 1024
                              ? `${settings.speedLimitKbPerSec / 1024} MB/s`
                              : `${settings.speedLimitKbPerSec} KB/s`}
                        </span>
                      </div>
                      <div className="flex flex-wrap gap-1.5">
                        {[
                          { v: 0, l: 'Off' },
                          { v: 512, l: '512 KB/s' },
                          { v: 2048, l: '2 MB/s' },
                          { v: 5120, l: '5 MB/s' },
                        ].map((preset) => (
                          <button
                            key={preset.v}
                            type="button"
                            onClick={() => setSettings((s) => ({ ...s, speedLimitKbPerSec: preset.v }))}
                            className={`rounded-lg border px-2.5 py-1 text-[11px] font-medium transition-colors ${
                              settings.speedLimitKbPerSec === preset.v
                                ? `${phonePalette.accentBg} border-transparent text-white`
                                : `${phonePalette.surfaceAlt} ${phonePalette.border} ${phonePalette.muted}`
                            }`}
                          >
                            {preset.l}
                          </button>
                        ))}
                      </div>
                    </div>
                  </div>

                  <div className={`border-t pt-4 space-y-3 ${phonePalette.border}`}>
                    <p className={`font-semibold ${phonePalette.accentText}`}>Built-in Browser</p>
                    <div className="flex items-center justify-between">
                      <div>
                        <p className="font-medium">Popup &amp; redirect blocker</p>
                        <p className={`text-[11px] ${phonePalette.muted}`}>Enabled by default</p>
                      </div>
                      <button
                        type="button"
                        role="switch"
                        aria-checked={settings.popupBlockerEnabled}
                        aria-label="Popup and redirect blocker"
                        onClick={() => setSettings((s) => ({ ...s, popupBlockerEnabled: !s.popupBlockerEnabled }))}
                        className={`relative h-6 w-11 rounded-full transition-colors ${
                          settings.popupBlockerEnabled ? phonePalette.accentBg : phonePalette.track
                        }`}
                      >
                        <span
                          className={`absolute top-0.5 h-5 w-5 rounded-full bg-white transition-transform ${
                            settings.popupBlockerEnabled ? 'left-[22px]' : 'left-0.5'
                          }`}
                        />
                      </button>
                    </div>
                  </div>

                  <div className={`border-t pt-4 space-y-2 ${phonePalette.border}`}>
                    <p className={`font-semibold ${phonePalette.accentText}`}>Appearance</p>
                    <div className="flex gap-1.5">
                      {(['light', 'dark', 'amoled'] as const).map((mode) => (
                        <button
                          key={mode}
                          type="button"
                          onClick={() => setSettings((s) => ({ ...s, themeMode: mode }))}
                          className={`flex-1 rounded-lg border px-2 py-1.5 text-[11px] font-medium capitalize transition-colors ${
                            settings.themeMode === mode
                              ? `${phonePalette.accentBg} border-transparent text-white`
                              : `${phonePalette.surfaceAlt} ${phonePalette.border} ${phonePalette.muted}`
                          }`}
                        >
                          {mode === 'amoled' ? 'AMOLED' : mode}
                        </button>
                      ))}
                    </div>
                  </div>
                </div>
              </div>
            ) : activeTab === 'browser' ? (
              /* Browser Tab */
              <div className="flex flex-1 flex-col overflow-hidden">
                <div className={`border-b px-2.5 pt-2 pb-1.5 ${phonePalette.surface} ${phonePalette.border}`}>
                  <form onSubmit={handleNavigate} className="flex items-center gap-1.5">
                    <div className={`flex flex-1 items-center gap-2 rounded-xl px-2.5 py-2 ${phonePalette.surfaceAlt}`}>
                      {settings.popupBlockerEnabled && (
                        <Shield
                          className={`h-3.5 w-3.5 shrink-0 ${phonePalette.accentText}`}
                          aria-label={`Popup blocker active (${blockedCount} blocked)`}
                        />
                      )}
                      <input
                        type="text"
                        aria-label="Browser address or search bar"
                        value={addressInput}
                        onChange={(e) => setAddressInput(e.target.value)}
                        className="w-full bg-transparent text-xs outline-none"
                      />
                    </div>
                    <button
                      type="button"
                      aria-label={isBookmarked ? 'Remove bookmark' : 'Bookmark page'}
                      onClick={toggleBookmark}
                      className={`rounded-lg p-1.5 ${isBookmarked ? phonePalette.accentText : phonePalette.muted}`}
                    >
                      <Bookmark className="h-4 w-4" fill={isBookmarked ? 'currentColor' : 'none'} />
                    </button>
                    <button
                      type="button"
                      aria-label="Open settings"
                      onClick={() => setShowSettings(true)}
                      className={`rounded-lg p-1.5 ${phonePalette.muted}`}
                    >
                      <Settings className="h-4 w-4" />
                    </button>
                  </form>

                  <div className={`mt-1 flex items-center justify-around ${phonePalette.muted}`}>
                    <button type="button" aria-label="Back" className="p-1.5 opacity-60">
                      <ArrowLeft className="h-4 w-4" />
                    </button>
                    <button type="button" aria-label="Forward" className="p-1.5 opacity-40">
                      <ArrowRight className="h-4 w-4" />
                    </button>
                    <button
                      type="button"
                      aria-label="Reload page"
                      onClick={() => setCurrentUrl(addressInput)}
                      className="p-1.5 hover:opacity-100"
                    >
                      <RotateCcw className="h-3.5 w-3.5" />
                    </button>
                    <button
                      type="button"
                      aria-label="Home"
                      onClick={() => {
                        setAddressInput('https://hub.example.org/downloads');
                        setCurrentUrl('https://hub.example.org/downloads');
                      }}
                      className="p-1.5 hover:opacity-100"
                    >
                      <Home className="h-4 w-4" />
                    </button>
                    <button
                      type="button"
                      aria-label="Bookmarks list"
                      onClick={() => setShowBookmarks((v) => !v)}
                      className={`p-1.5 ${showBookmarks ? phonePalette.accentText : ''}`}
                    >
                      <FolderOpen className="h-4 w-4" />
                    </button>
                  </div>
                </div>

                {/* Inline Bookmarks Panel or Web Page Content */}
                <div className="flex-1 space-y-3 overflow-y-auto px-3.5 py-3.5">
                  {popupNotice && (
                    <div className={`rounded-lg border px-3 py-2 text-[11px] font-medium ${phonePalette.surface} ${phonePalette.border} ${phonePalette.accentText}`}>
                      {popupNotice}
                    </div>
                  )}

                  {showBookmarks ? (
                    <div className="space-y-2">
                      <div className="flex items-center justify-between">
                        <span className="text-xs font-semibold">Saved Bookmarks</span>
                        <button
                          type="button"
                          onClick={() => setShowBookmarks(false)}
                          className={`text-[11px] ${phonePalette.muted}`}
                        >
                          Close
                        </button>
                      </div>
                      {bookmarks.map((bm) => (
                        <button
                          key={bm.id}
                          type="button"
                          onClick={() => {
                            setAddressInput(bm.url);
                            setCurrentUrl(bm.url);
                            setShowBookmarks(false);
                          }}
                          className={`flex w-full flex-col rounded-xl border p-3 text-left ${phonePalette.surface} ${phonePalette.border}`}
                        >
                          <span className="text-xs font-medium">{bm.title}</span>
                          <span className={`truncate text-[10px] ${phonePalette.muted}`}>{bm.url}</span>
                        </button>
                      ))}
                    </div>
                  ) : (
                    <>
                      <div className="space-y-1">
                        <p className={`text-[11px] font-mono truncate ${phonePalette.muted}`}>{currentUrl}</p>
                        <h3 className="text-sm font-semibold">Sample Download Hub</h3>
                        <p className={`text-[11px] ${phonePalette.muted}`}>
                          Tap any file below to trigger WebView automatic download interception.
                          Popups blocked: <span className="font-mono tabular-nums">{blockedCount}</span>
                        </p>
                      </div>

                      <div className="space-y-2">
                        {SAMPLE_LINKS.map((sample) => {
                          const Icon = categoryIcon(detectCategory(sample.fileName));
                          return (
                            <button
                              key={sample.id}
                              type="button"
                              onClick={() => openCaptureForSample(sample)}
                              className={`flex w-full items-center gap-2.5 rounded-xl border p-3 text-left transition-colors hover:border-sky-500/60 ${phonePalette.surface} ${phonePalette.border}`}
                            >
                              <Icon className={`h-4 w-4 shrink-0 ${phonePalette.accentText}`} />
                              <div className="min-w-0 flex-1">
                                <p className="truncate text-xs font-semibold">{sample.label}</p>
                                <p className={`truncate font-mono text-[10px] ${phonePalette.muted}`}>
                                  {sample.note}
                                </p>
                              </div>
                              <Download className={`h-3.5 w-3.5 shrink-0 ${phonePalette.muted}`} />
                            </button>
                          );
                        })}
                      </div>

                      <button
                        type="button"
                        onClick={handleTestPopup}
                        className={`w-full rounded-xl border px-3 py-2 text-[11px] font-medium ${phonePalette.surfaceAlt} ${phonePalette.border} ${phonePalette.muted}`}
                      >
                        Trigger simulated ad popup redirect
                      </button>
                    </>
                  )}
                </div>
              </div>
            ) : (
              /* Downloads Tab */
              <div className="flex flex-1 flex-col overflow-hidden">
                <div className={`border-b ${phonePalette.surface} ${phonePalette.border}`}>
                  <div className="flex items-center justify-between px-4 py-3">
                    <div>
                      <h2 className="text-base font-bold leading-tight">Downloads</h2>
                      <p className={`font-mono text-[11px] tabular-nums ${phonePalette.muted}`}>
                        {activeItems.length > 0
                          ? `${formatSpeed(totalSpeed)} · ${totalActiveThreads} threads`
                          : `${downloads.length} items · Downloads/TurboDM`}
                      </p>
                    </div>
                    <button
                      type="button"
                      aria-label="Open settings"
                      onClick={() => setShowSettings(true)}
                      className={`rounded-lg p-1.5 ${phonePalette.muted}`}
                    >
                      <Settings className="h-4 w-4" />
                    </button>
                  </div>

                  <div className="grid grid-cols-4 px-1 text-[11px] font-medium">
                    {(
                      [
                        ['downloading', `Active (${activeItems.length})`],
                        ['paused', `Paused (${pausedItems.length})`],
                        ['queued', `Queue (${queuedItems.length})`],
                        ['completed', `Done (${completedItems.length})`],
                      ] as const
                    ).map(([key, label]) => (
                      <button
                        key={key}
                        type="button"
                        onClick={() => setDlFilter(key)}
                        className={`border-b-2 px-1 py-2 whitespace-nowrap transition-colors ${
                          dlFilter === key
                            ? `border-sky-500 ${phonePalette.accentText}`
                            : `border-transparent ${phonePalette.muted}`
                        }`}
                      >
                        {label}
                      </button>
                    ))}
                  </div>
                </div>

                <div className="flex-1 space-y-2.5 overflow-y-auto px-3 py-3">
                  {filteredDownloads.length === 0 ? (
                    <div className={`flex h-full flex-col items-center justify-center px-6 text-center ${phonePalette.muted}`}>
                      <Download className="mb-2 h-6 w-6 opacity-60" />
                      <p className="text-xs font-medium">No items in this view</p>
                      <p className="mt-1 text-[11px]">
                        Switch to the Browser tab to capture a file automatically.
                      </p>
                    </div>
                  ) : (
                    filteredDownloads.map((item) => {
                      const Icon = categoryIcon(item.category);
                      const pct = item.totalBytes > 0 ? Math.round((item.downloadedBytes / item.totalBytes) * 100) : 0;
                      const remaining = Math.max(0, item.totalBytes - item.downloadedBytes);
                      return (
                        <div
                          key={item.id}
                          className={`space-y-2 rounded-xl border p-3 ${phonePalette.surface} ${phonePalette.border}`}
                        >
                          <div className="flex items-start gap-2.5">
                            <Icon
                              className={`mt-0.5 h-4 w-4 shrink-0 ${
                                item.status === 'completed'
                                  ? 'text-emerald-500'
                                  : item.status === 'paused' || item.status === 'queued'
                                    ? 'text-amber-500'
                                    : phonePalette.accentText
                              }`}
                            />
                            <div className="min-w-0 flex-1">
                              <p className="truncate text-xs font-semibold">{item.fileName}</p>
                              <p className={`text-[10px] ${phonePalette.muted}`}>
                                {item.category} · {item.supportsRanges ? `${item.connections} conn` : '1 conn fallback'}
                              </p>
                            </div>
                            <div className="flex shrink-0 items-center gap-0.5">
                              {item.status === 'downloading' && (
                                <button
                                  type="button"
                                  aria-label={`Pause ${item.fileName}`}
                                  onClick={() => updateDownloadStatus(item.id, 'paused')}
                                  className={`rounded-md p-1 ${phonePalette.muted} hover:opacity-100`}
                                >
                                  <Pause className="h-3.5 w-3.5" />
                                </button>
                              )}
                              {(item.status === 'paused' || item.status === 'queued') && (
                                <button
                                  type="button"
                                  aria-label={`Resume ${item.fileName}`}
                                  onClick={() => updateDownloadStatus(item.id, 'downloading')}
                                  className={`rounded-md p-1 ${phonePalette.accentText}`}
                                >
                                  <Play className="h-3.5 w-3.5" />
                                </button>
                              )}
                              <button
                                type="button"
                                aria-label={`Delete ${item.fileName}`}
                                onClick={() => deleteDownload(item.id)}
                                className={`rounded-md p-1 ${phonePalette.muted}`}
                              >
                                <Trash2 className="h-3.5 w-3.5" />
                              </button>
                            </div>
                          </div>

                          {/* Multi-Connection Segment Bar */}
                          {item.status !== 'completed' && (
                            <div
                              className="flex h-1.5 w-full gap-[1.5px]"
                              aria-label={`Download progress ${pct}%`}
                            >
                              {item.chunks.map((chunk) => {
                                const size = Math.max(1, chunk.endByte - chunk.startByte + 1);
                                const fill = chunk.completed
                                  ? 100
                                  : Math.min(100, Math.round(((chunk.currentByte - chunk.startByte) / size) * 100));
                                return (
                                  <div
                                    key={chunk.index}
                                    className={`h-full flex-1 overflow-hidden rounded-[2px] ${phonePalette.track}`}
                                  >
                                    <div
                                      className={`h-full ${
                                        chunk.completed
                                          ? 'bg-emerald-500'
                                          : item.status === 'paused'
                                            ? 'bg-amber-500'
                                            : 'bg-sky-500'
                                      }`}
                                      style={{ width: `${fill}%` }}
                                    />
                                  </div>
                                );
                              })}
                            </div>
                          )}

                          <div className={`flex items-center justify-between font-mono text-[10px] tabular-nums ${phonePalette.muted}`}>
                            <span className="truncate">
                              {item.status === 'completed'
                                ? `Downloads/TurboDM/${item.category}`
                                : `${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}`}
                            </span>
                            <span className="shrink-0 pl-2">
                              {item.status === 'downloading'
                                ? `${formatSpeed(item.speedBytesPerSec)} · ${formatEta(remaining, item.speedBytesPerSec)}`
                                : item.status === 'paused'
                                  ? `${pct}% saved`
                                  : item.status === 'queued'
                                    ? 'Queued'
                                    : formatBytes(item.totalBytes)}
                            </span>
                          </div>
                        </div>
                      );
                    })
                  )}
                </div>
              </div>
            )}

            {/* Automatic Download Capture Bottom Sheet */}
            {capturePrompt && (
              <div className="absolute inset-0 z-20 flex flex-col justify-end bg-black/55">
                <div className={`space-y-3.5 rounded-t-2xl border-t px-4 pt-4 pb-5 ${phonePalette.surface} ${phonePalette.border}`}>
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-1.5">
                      <Zap className={`h-4 w-4 ${phonePalette.accentText}`} />
                      <span className="text-sm font-semibold">New Download Captured</span>
                    </div>
                    <button
                      type="button"
                      aria-label="Close download capture dialog"
                      onClick={() => setCapturePrompt(null)}
                      className={`p-1 ${phonePalette.muted}`}
                    >
                      <X className="h-4 w-4" />
                    </button>
                  </div>

                  <div className="space-y-1">
                    <label htmlFor="capture-filename" className={`text-[11px] font-medium ${phonePalette.muted}`}>
                      File name
                    </label>
                    <input
                      id="capture-filename"
                      type="text"
                      value={capturePrompt.fileName}
                      onChange={(e) => setCapturePrompt({ ...capturePrompt, fileName: e.target.value })}
                      className={`w-full rounded-lg border px-3 py-2 text-xs outline-none focus:border-sky-500 ${phonePalette.surfaceAlt} ${phonePalette.border}`}
                    />
                  </div>

                  <div className={`flex items-center justify-between text-[11px] ${phonePalette.muted}`}>
                    <span>Downloads/TurboDM/{detectCategory(capturePrompt.fileName)}</span>
                    <span className={`font-mono font-semibold tabular-nums ${phonePalette.text}`}>
                      {formatBytes(capturePrompt.totalBytes)}
                    </span>
                  </div>

                  <p className={`text-[11px] ${phonePalette.muted}`}>
                    {capturePrompt.supportsRanges
                      ? 'Multi-range acceleration supported · Resumable'
                      : 'No byte ranges advertised · Automatic single-stream fallback'}
                  </p>

                  <div className="space-y-1.5">
                    <div className="flex items-center justify-between text-xs">
                      <label htmlFor="capture-connections" className="font-medium">
                        Parallel Connections
                      </label>
                      <span className={`font-mono font-semibold tabular-nums ${phonePalette.accentText}`}>
                        {capturePrompt.supportsRanges
                          ? `${capturePrompt.connections} threads`
                          : '1 thread (fallback)'}
                      </span>
                    </div>
                    <input
                      id="capture-connections"
                      type="range"
                      min={1}
                      max={32}
                      disabled={!capturePrompt.supportsRanges}
                      value={capturePrompt.connections}
                      onChange={(e) =>
                        setCapturePrompt({ ...capturePrompt, connections: Number(e.target.value) })
                      }
                      className={`turbo-slider w-full ${phonePalette.track}`}
                    />
                  </div>

                  <div className="flex gap-2 pt-1">
                    <button
                      type="button"
                      onClick={() => setCapturePrompt(null)}
                      className={`flex-1 rounded-xl border py-2.5 text-xs font-semibold ${phonePalette.border} ${phonePalette.muted}`}
                    >
                      Cancel
                    </button>
                    <button
                      type="button"
                      onClick={handleStartCaptured}
                      className={`flex flex-[1.4] items-center justify-center gap-1.5 rounded-xl py-2.5 text-xs font-semibold text-white ${phonePalette.accentBg}`}
                    >
                      <Check className="h-3.5 w-3.5" />
                      Start Download
                    </button>
                  </div>
                </div>
              </div>
            )}
          </div>

          {/* Two-Tab Material 3 Bottom Navigation */}
          {!showSettings && (
            <nav
              aria-label="Android app bottom navigation"
              className={`grid shrink-0 grid-cols-2 border-t px-4 pt-2 pb-3 ${phonePalette.surface} ${phonePalette.border}`}
            >
              <button
                type="button"
                onClick={() => setActiveTab('browser')}
                className={`flex flex-col items-center gap-1 text-[11px] font-medium ${
                  activeTab === 'browser' ? phonePalette.accentText : phonePalette.muted
                }`}
              >
                <Globe className="h-4 w-4" />
                <span>Browser</span>
              </button>
              <button
                type="button"
                onClick={() => setActiveTab('downloads')}
                className={`relative flex flex-col items-center gap-1 text-[11px] font-medium ${
                  activeTab === 'downloads' ? phonePalette.accentText : phonePalette.muted
                }`}
              >
                <div className="relative">
                  <Download className="h-4 w-4" />
                  {activeItems.length + queuedItems.length > 0 && (
                    <span className="absolute -top-1.5 -right-2.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-sky-500 px-1 font-mono text-[9px] font-bold text-white tabular-nums">
                      {activeItems.length + queuedItems.length}
                    </span>
                  )}
                </div>
                <span>Downloads</span>
              </button>
            </nav>
          )}
        </div>
      </div>
    </div>
  );
}
