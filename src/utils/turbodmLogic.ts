export type DownloadCategory = 'Videos' | 'Music' | 'APKs' | 'Documents' | 'Archives' | 'Other';

export type DownloadStatus = 'downloading' | 'paused' | 'queued' | 'completed' | 'cancelled';

export interface SimChunk {
  index: number;
  startByte: number;
  endByte: number;
  currentByte: number;
  completed: boolean;
}

export interface SimDownload {
  id: string;
  fileName: string;
  url: string;
  category: DownloadCategory;
  totalBytes: number;
  downloadedBytes: number;
  connections: number;
  supportsRanges: boolean;
  status: DownloadStatus;
  speedBytesPerSec: number;
  chunks: SimChunk[];
  createdAt: number;
}

export interface SimBookmark {
  id: string;
  title: string;
  url: string;
}

export interface SimSettings {
  defaultConnections: number;
  maxSimultaneousDownloads: number;
  wifiOnly: boolean;
  speedLimitKbPerSec: number;
  popupBlockerEnabled: boolean;
  themeMode: 'light' | 'dark' | 'amoled';
}

export function detectCategory(fileName: string): DownloadCategory {
  const ext = fileName.split('.').pop()?.toLowerCase() ?? '';
  if (['mp4', 'mkv', 'webm', 'avi', 'mov', 'm4v'].includes(ext)) return 'Videos';
  if (['mp3', 'wav', 'flac', 'aac', 'ogg', 'm4a'].includes(ext)) return 'Music';
  if (['apk', 'xapk', 'apks'].includes(ext)) return 'APKs';
  if (['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'txt', 'csv', 'epub'].includes(ext)) return 'Documents';
  if (['zip', 'rar', '7z', 'tar', 'gz', 'tgz', 'iso'].includes(ext)) return 'Archives';
  return 'Other';
}

export function formatBytes(bytes: number): string {
  if (bytes < 0) return 'Unknown size';
  if (bytes < 1024) return `${Math.round(bytes)} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  const mb = kb / 1024;
  if (mb < 1024) return `${mb.toFixed(2)} MB`;
  const gb = mb / 1024;
  return `${gb.toFixed(2)} GB`;
}

export function formatSpeed(bytesPerSec: number): string {
  if (bytesPerSec <= 0) return '0 KB/s';
  const kb = bytesPerSec / 1024;
  if (kb < 1024) return `${kb.toFixed(0)} KB/s`;
  return `${(kb / 1024).toFixed(2)} MB/s`;
}

export function formatEta(remainingBytes: number, speedBytesPerSec: number): string {
  if (remainingBytes <= 0) return '0s';
  if (speedBytesPerSec <= 0) return '--';
  const seconds = Math.ceil(remainingBytes / speedBytesPerSec);
  if (seconds < 60) return `${seconds}s`;
  const mins = Math.floor(seconds / 60);
  const secs = seconds % 60;
  if (mins < 60) return `${mins}m ${String(secs).padStart(2, '0')}s`;
  const hours = Math.floor(mins / 60);
  const remMins = mins % 60;
  return `${hours}h ${String(remMins).padStart(2, '0')}m`;
}

export function createChunkPlan(totalBytes: number, requestedConnections: number, initialFraction = 0): SimChunk[] {
  const minChunkBytes = 64 * 1024;
  const maxBySize = Math.max(1, Math.floor(totalBytes / minChunkBytes));
  const count = Math.max(1, Math.min(32, Math.min(requestedConnections, maxBySize)));
  const base = Math.floor(totalBytes / count);
  const remainder = totalBytes % count;

  const chunks: SimChunk[] = [];
  let start = 0;
  for (let i = 0; i < count; i++) {
    const size = base + (i < remainder ? 1 : 0);
    const end = start + size - 1;
    // Slight deterministic stagger so active segments visually read like real parallel sockets
    const stagger = initialFraction > 0 ? Math.min(0.99, Math.max(0.02, initialFraction + ((i % 5) - 2) * 0.05)) : 0;
    const current = initialFraction >= 1 ? end + 1 : start + Math.floor(size * stagger);
    chunks.push({
      index: i,
      startByte: start,
      endByte: end,
      currentByte: Math.min(current, end + 1),
      completed: current > end,
    });
    start = end + 1;
  }
  return chunks;
}

export function advanceDownloadTick(
  task: SimDownload,
  elapsedSec: number,
  speedLimitKbPerSec: number,
  activeCount: number
): SimDownload {
  if (task.status !== 'downloading') return task;

  const effectiveThreads = task.supportsRanges ? task.connections : 1;
  // Logarithmic acceleration curve modeling multi-connection HTTP throughput scaling
  const rawBytesPerSec = (1.6 + Math.log2(effectiveThreads + 1) * 3.8) * 1024 * 1024;
  const capBytesPerSec = speedLimitKbPerSec > 0
    ? (speedLimitKbPerSec * 1024) / Math.max(1, activeCount)
    : Number.POSITIVE_INFINITY;
  const targetSpeed = Math.min(rawBytesPerSec, capBytesPerSec);
  const tickBudget = Math.max(1, Math.floor(targetSpeed * elapsedSec));

  const incomplete = task.chunks.filter((c) => !c.completed);
  if (incomplete.length === 0) {
    return {
      ...task,
      downloadedBytes: task.totalBytes,
      speedBytesPerSec: 0,
      status: 'completed',
    };
  }

  const perChunkStep = Math.max(1, Math.floor(tickBudget / incomplete.length));
  let gained = 0;

  const nextChunks = task.chunks.map((chunk, idx) => {
    if (chunk.completed) return chunk;
    // Slight deterministic per-socket variance
    const variance = 0.78 + ((idx * 17 + Math.floor(chunk.currentByte / 1024)) % 45) / 100;
    const step = Math.max(1, Math.floor(perChunkStep * variance));
    const nextByte = Math.min(chunk.endByte + 1, chunk.currentByte + step);
    gained += nextByte - chunk.currentByte;
    return {
      ...chunk,
      currentByte: nextByte,
      completed: nextByte > chunk.endByte,
    };
  });

  const downloadedBytes = nextChunks.reduce((sum, c) => sum + (c.currentByte - c.startByte), 0);
  const allDone = nextChunks.every((c) => c.completed);

  return {
    ...task,
    chunks: nextChunks,
    downloadedBytes: Math.min(task.totalBytes, downloadedBytes),
    speedBytesPerSec: allDone ? 0 : Math.round(gained / Math.max(0.05, elapsedSec)),
    status: allDone ? 'completed' : 'downloading',
  };
}

export function classifyFileGroup(filePath: string): string {
  if (filePath.startsWith('.github/')) return 'GitHub Actions CI';
  if (filePath.includes('/ui/')) return 'Compose UI';
  if (filePath.includes('/engine/')) return 'Download Engine';
  if (filePath.includes('/data/')) return 'Room & DataStore';
  if (filePath.includes('/browser/')) return 'Browser & Blocker';
  if (filePath.includes('/service/')) return 'Foreground Service';
  if (filePath.includes('/res/')) return 'Android Resources';
  if (filePath.endsWith('.kts') || filePath.endsWith('.toml') || filePath.endsWith('.properties')) {
    return 'Gradle & Build';
  }
  return 'Root & Manifest';
}

export function resolveAddressOrSearch(input: string): string {
  const trimmed = input.trim();
  if (!trimmed) return '';
  if (/^https?:\/\//i.test(trimmed)) return trimmed;
  if (!trimmed.includes(' ') && trimmed.includes('.') && !trimmed.endsWith('.')) {
    return `https://${trimmed}`;
  }
  return `https://www.google.com/search?q=${encodeURIComponent(trimmed)}`;
}
