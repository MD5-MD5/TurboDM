import { Download, GitBranch, ShieldCheck, Smartphone } from 'lucide-react';

interface BuildGuideViewProps {
  totalFiles: number;
  onDownloadZip: () => void;
}

const VERSION_MATRIX = [
  { component: 'Gradle', version: '8.11.1', notes: 'Pinned in setup-gradle@v4 & wrapper properties' },
  { component: 'Android Gradle Plugin', version: '8.7.3', notes: 'Supports Gradle 8.11.1 & SDK 35' },
  { component: 'Kotlin & Compose Plugin', version: '2.0.21', notes: 'Built-in Compose compiler plugin' },
  { component: 'KSP', version: '2.0.21-1.0.28', notes: 'Exact match for Kotlin 2.0.21' },
  { component: 'JDK', version: 'Temurin 17', notes: 'Source/target/jvmTarget = 17' },
  { component: 'Android SDK', version: 'min 26 · target 35 · compile 35', notes: 'Android 8.0 through Android 15+' },
  { component: 'Compose BOM', version: '2024.12.01', notes: 'Material 3 1.3.1 + Icons Extended' },
  { component: 'Room / OkHttp / Coroutines', version: '2.6.1 / 4.12.0 / 1.9.0', notes: 'Persisted offsets & pooled HTTP sockets' },
];

const PERMISSIONS = [
  { name: 'INTERNET', reason: 'HTTP/HTTPS probing and parallel byte-range downloads' },
  { name: 'ACCESS_NETWORK_STATE', reason: 'Monitors Wi-Fi vs mobile data for Wi-Fi only mode' },
  { name: 'POST_NOTIFICATIONS', reason: 'Runtime requested on Android 13+ for speed & controls' },
  { name: 'FOREGROUND_SERVICE', reason: 'Keeps active transfers alive when screen locks' },
  { name: 'FOREGROUND_SERVICE_DATA_SYNC', reason: 'Android 14/15/16 dataSync service compliance' },
  { name: 'WRITE_EXTERNAL_STORAGE (maxSdk 28)', reason: 'Android 8–9 only; API 29+ uses MediaStore scoped storage' },
];

export function BuildGuideView({ totalFiles, onDownloadZip }: BuildGuideViewProps) {
  return (
    <div className="mx-auto w-full max-w-5xl space-y-10">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-slate-200 pb-6">
        <div className="space-y-2">
          <p className="text-xs font-medium text-slate-500">
            Zero-Setup GitHub Actions · {totalFiles} project files bundled
          </p>
          <h2 className="text-2xl font-bold tracking-tight text-slate-900">
            Push once, install your APK directly from GitHub Releases.
          </h2>
        </div>
        <button
          type="button"
          onClick={onDownloadZip}
          className="inline-flex items-center gap-2 rounded-lg bg-sky-600 px-4 py-2 text-xs font-semibold text-white transition-colors hover:bg-sky-700 whitespace-nowrap"
        >
          <Download className="h-4 w-4" />
          Download ZIP ({totalFiles} files)
        </button>
      </div>

      {/* 3-Step Flow */}
      <div className="grid grid-cols-1 gap-6 md:grid-cols-3">
        <div className="space-y-2 rounded-xl border border-slate-200 bg-white p-5">
          <GitBranch className="h-5 w-5 text-sky-600" />
          <h3 className="text-sm font-semibold text-slate-900">01. Upload to GitHub</h3>
          <p className="text-xs leading-relaxed text-slate-600">
            Extract <span className="font-mono">TurboDM-android.zip</span> and push its contents
            (including <span className="font-mono">.github/workflows/build-apk.yml</span>) to the{' '}
            <span className="font-mono">main</span> branch of a new GitHub repository.
          </p>
        </div>

        <div className="space-y-2 rounded-xl border border-slate-200 bg-white p-5">
          <ShieldCheck className="h-5 w-5 text-sky-600" />
          <h3 className="text-sm font-semibold text-slate-900">02. Automated Cloud Build</h3>
          <p className="text-xs leading-relaxed text-slate-600">
            GitHub Actions automatically runs Temurin JDK 17 and Gradle 8.11.1—even without a
            <span className="font-mono"> gradle-wrapper.jar</span>—to compile{' '}
            <span className="font-mono">assembleDebug</span> and verify output.
          </p>
        </div>

        <div className="space-y-2 rounded-xl border border-slate-200 bg-white p-5">
          <Smartphone className="h-5 w-5 text-sky-600" />
          <h3 className="text-sm font-semibold text-slate-900">03. Install on Phone</h3>
          <p className="text-xs leading-relaxed text-slate-600">
            Open the repository&rsquo;s <strong>Releases</strong> tab on your Android phone and tap{' '}
            <span className="font-mono">TurboDM-latest.apk</span>. The APK is also saved as a
            30-day workflow artifact.
          </p>
        </div>
      </div>

      {/* Compatibility Matrix */}
      <div className="space-y-3">
        <h3 className="text-base font-semibold text-slate-900">Verified Version Compatibility Matrix</h3>
        <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
          <table className="w-full min-w-[540px] border-collapse text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50 text-slate-600">
                <th className="px-4 py-2.5 font-semibold">Component</th>
                <th className="px-4 py-2.5 font-semibold">Pinned Version</th>
                <th className="px-4 py-2.5 font-semibold">Notes</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {VERSION_MATRIX.map((row) => (
                <tr key={row.component} className="hover:bg-slate-50/70">
                  <td className="px-4 py-2.5 font-medium text-slate-900">{row.component}</td>
                  <td className="px-4 py-2.5 font-mono text-sky-700 tabular-nums">{row.version}</td>
                  <td className="px-4 py-2.5 text-slate-600">{row.notes}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Permissions & Capture Scope */}
      <div className="space-y-3">
        <div className="flex flex-wrap items-baseline justify-between gap-2">
          <h3 className="text-base font-semibold text-slate-900">Manifest Permissions &amp; Capture Scope</h3>
          <p className="text-xs text-slate-500">
            No link intent filters · No external browser hooks · No clipboard monitors
          </p>
        </div>
        <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
          <table className="w-full min-w-[540px] border-collapse text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50 text-slate-600">
                <th className="px-4 py-2.5 font-semibold">Permission</th>
                <th className="px-4 py-2.5 font-semibold">Purpose</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {PERMISSIONS.map((perm) => (
                <tr key={perm.name} className="hover:bg-slate-50/70">
                  <td className="px-4 py-2.5 font-mono text-slate-900">{perm.name}</td>
                  <td className="px-4 py-2.5 text-slate-600">{perm.reason}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
