import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.cwd(), 'turbodm-android');

function walk(dir: string, base = ''): string[] {
  const results: string[] = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    const rel = path.posix.join(base, entry.name);
    if (entry.isDirectory()) {
      results.push(...walk(full, rel));
    } else {
      results.push(rel);
    }
  }
  return results;
}

function read(relPath: string): string {
  return fs.readFileSync(path.join(ROOT, relPath), 'utf-8');
}

function checkBalancedDelimiters(code: string, label: string): void {
  const stack: string[] = [];
  let inLineComment = false;
  let inBlockComment = false;
  let inString = false;
  let inTripleString = false;
  let inChar = false;

  for (let i = 0; i < code.length; i++) {
    const ch = code[i];
    const next = code[i + 1];

    if (inLineComment) {
      if (ch === '\n') inLineComment = false;
      continue;
    }
    if (inBlockComment) {
      if (ch === '*' && next === '/') {
        inBlockComment = false;
        i++;
      }
      continue;
    }
    if (inTripleString) {
      if (ch === '"' && next === '"' && code[i + 2] === '"') {
        inTripleString = false;
        i += 2;
      }
      continue;
    }
    if (inString) {
      if (ch === '\\') {
        i++;
        continue;
      }
      if (ch === '"') inString = false;
      continue;
    }
    if (inChar) {
      if (ch === '\\') {
        i++;
        continue;
      }
      if (ch === "'") inChar = false;
      continue;
    }

    if (ch === '/' && next === '/') {
      inLineComment = true;
      i++;
      continue;
    }
    if (ch === '/' && next === '*') {
      inBlockComment = true;
      i++;
      continue;
    }
    if (ch === '"' && next === '"' && code[i + 2] === '"') {
      inTripleString = true;
      i += 2;
      continue;
    }
    if (ch === '"') {
      inString = true;
      continue;
    }
    if (ch === "'") {
      inChar = true;
      continue;
    }

    if (ch === '{' || ch === '(' || ch === '[') {
      stack.push(ch);
    } else if (ch === '}' || ch === ')' || ch === ']') {
      const open = stack.pop();
      const expected = open === '{' ? '}' : open === '(' ? ')' : ']';
      assert.equal(ch, expected, `Mismatched delimiter in ${label} near index ${i}: expected ${expected}, got ${ch}`);
    }
  }

  assert.equal(stack.length, 0, `Unclosed delimiter(s) in ${label}: ${stack.join(', ')}`);
}

test('all required Android project and GitHub Actions files exist', () => {
  const required = [
    '.gitignore',
    '.github/workflows/build-apk.yml',
    'README.md',
    'settings.gradle.kts',
    'build.gradle.kts',
    'gradle.properties',
    'gradle/libs.versions.toml',
    'gradle/wrapper/gradle-wrapper.properties',
    'app/build.gradle.kts',
    'app/proguard-rules.pro',
    'app/src/main/AndroidManifest.xml',
    'app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml',
    'app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml',
    'app/src/main/res/drawable/ic_launcher_background.xml',
    'app/src/main/res/drawable/ic_launcher_foreground.xml',
    'app/src/main/res/drawable/ic_stat_download.xml',
    'app/src/main/res/values/colors.xml',
    'app/src/main/res/values/strings.xml',
    'app/src/main/res/values/themes.xml',
    'app/src/main/res/xml/file_paths.xml',
    'app/src/main/java/com/turbodm/app/TurboDMApplication.kt',
    'app/src/main/java/com/turbodm/app/MainActivity.kt',
    'app/src/main/java/com/turbodm/app/data/model/DownloadModels.kt',
    'app/src/main/java/com/turbodm/app/data/db/DownloadEntities.kt',
    'app/src/main/java/com/turbodm/app/data/db/DownloadDao.kt',
    'app/src/main/java/com/turbodm/app/data/db/TurboDMDatabase.kt',
    'app/src/main/java/com/turbodm/app/data/preferences/SettingsRepository.kt',
    'app/src/main/java/com/turbodm/app/browser/PopupBlocker.kt',
    'app/src/main/java/com/turbodm/app/browser/DownloadInterceptor.kt',
    'app/src/main/java/com/turbodm/app/engine/FilenameUtils.kt',
    'app/src/main/java/com/turbodm/app/engine/SpeedLimiter.kt',
    'app/src/main/java/com/turbodm/app/engine/FileProber.kt',
    'app/src/main/java/com/turbodm/app/engine/StorageSaver.kt',
    'app/src/main/java/com/turbodm/app/engine/DownloadEngine.kt',
    'app/src/main/java/com/turbodm/app/engine/DownloadManager.kt',
    'app/src/main/java/com/turbodm/app/service/DownloadForegroundService.kt',
    'app/src/main/java/com/turbodm/app/ui/theme/Theme.kt',
    'app/src/main/java/com/turbodm/app/ui/state/MainViewModel.kt',
    'app/src/main/java/com/turbodm/app/ui/components/ChunkProgressBar.kt',
    'app/src/main/java/com/turbodm/app/ui/components/DownloadCaptureSheet.kt',
    'app/src/main/java/com/turbodm/app/ui/components/DownloadItemCard.kt',
    'app/src/main/java/com/turbodm/app/ui/screens/BrowserScreen.kt',
    'app/src/main/java/com/turbodm/app/ui/screens/DownloadsScreen.kt',
    'app/src/main/java/com/turbodm/app/ui/screens/SettingsScreen.kt',
    'app/src/main/java/com/turbodm/app/ui/TurboDMApp.kt',
  ];

  for (const rel of required) {
    assert.equal(fs.existsSync(path.join(ROOT, rel)), true, `Missing required file: ${rel}`);
  }
});

test('no TODO/FIXME/placeholder stubs exist in Android project files', () => {
  const files = walk(ROOT);
  for (const rel of files) {
    const content = read(rel);
    assert.equal(/\b(TODO|FIXME|HACK)\b/.test(content), false, `Found placeholder marker in ${rel}`);
  }
});

test('AndroidManifest declares exact required permissions and excludes external link/clipboard hooks', () => {
  const manifest = read('app/src/main/AndroidManifest.xml');
  const expectedPerms = [
    'android.permission.INTERNET',
    'android.permission.ACCESS_NETWORK_STATE',
    'android.permission.POST_NOTIFICATIONS',
    'android.permission.FOREGROUND_SERVICE',
    'android.permission.FOREGROUND_SERVICE_DATA_SYNC',
  ];
  for (const perm of expectedPerms) {
    assert.equal(manifest.includes(perm), true, `Missing permission ${perm}`);
  }
  assert.equal(manifest.includes('android:foregroundServiceType="dataSync"'), true);
  assert.equal(manifest.includes('android.intent.category.BROWSABLE'), false, 'Must not register system-wide link filters');
  assert.equal(manifest.includes('android.intent.action.VIEW'), false, 'Must not intercept external browser VIEW intents');

  const ktFiles = walk(ROOT).filter((f) => f.endsWith('.kt'));
  for (const rel of ktFiles) {
    const content = read(rel);
    assert.equal(content.includes('addPrimaryClipChangedListener'), false, `Unexpected background clipboard monitor in ${rel}`);
    assert.equal(content.includes('OnPrimaryClipChangedListener'), false, `Unexpected background clipboard listener in ${rel}`);
  }
});

test('GitHub Actions workflow satisfies automated APK release requirements', () => {
  const yml = read('.github/workflows/build-apk.yml');
  assert.equal(yml.includes('branches:\n      - main'), true);
  assert.equal(yml.includes('workflow_dispatch:'), true);
  assert.equal(yml.includes('contents: write'), true);
  assert.equal(yml.includes('actions/checkout@v4'), true);
  assert.equal(yml.includes('actions/setup-java@v4'), true);
  assert.equal(yml.includes("java-version: '17'"), true);
  assert.equal(yml.includes('gradle/actions/setup-gradle@v4'), true);
  assert.equal(yml.includes("gradle-version: '8.11.1'"), true);
  assert.equal(yml.includes('assembleDebug'), true);
  assert.equal(yml.includes('actions/upload-artifact@v4'), true);
  assert.equal(yml.includes('softprops/action-gh-release@v2'), true);
});

test('Kotlin/Gradle SDK and version matrix are mutually compatible', () => {
  const toml = read('gradle/libs.versions.toml');
  const appGradle = read('app/build.gradle.kts');
  assert.equal(appGradle.includes('compileSdk = 35'), true);
  assert.equal(appGradle.includes('targetSdk = 35'), true);
  assert.equal(appGradle.includes('minSdk = 26'), true);
  assert.equal(toml.includes('kotlin = "2.0.21"'), true);
  assert.equal(toml.includes('ksp = "2.0.21-1.0.28"'), true);
  assert.equal(toml.includes('agp = "8.7.3"'), true);
  assert.equal(toml.includes('composeBom = "2024.12.01"'), true);
  assert.equal(appGradle.includes('kotlinCompilerExtensionVersion'), false, 'Should use Kotlin 2.0 compose plugin instead');
});

test('every Kotlin file has matching package declaration and balanced delimiters', () => {
  const ktFiles = walk(ROOT).filter((f) => f.endsWith('.kt'));
  for (const rel of ktFiles) {
    const content = read(rel);
    checkBalancedDelimiters(content, rel);
    const expectedDir = path.posix.dirname(rel).replace('app/src/main/java/', '').replaceAll('/', '.');
    const pkgMatch = content.match(/^package\s+([a-zA-Z0-9_.]+)/m);
    assert.ok(pkgMatch, `Missing package statement in ${rel}`);
    assert.equal(pkgMatch[1], expectedDir, `Package mismatch in ${rel}: got ${pkgMatch[1]}, expected ${expectedDir}`);
  }
  const ktsFiles = walk(ROOT).filter((f) => f.endsWith('.kts'));
  for (const rel of ktsFiles) {
    checkBalancedDelimiters(read(rel), rel);
  }
});

test('every XML resource has a valid declaration and non-empty root element', () => {
  const xmlFiles = walk(ROOT).filter((f) => f.endsWith('.xml'));
  assert.ok(xmlFiles.length >= 10);
  for (const rel of xmlFiles) {
    const content = read(rel).trim();
    assert.equal(content.startsWith('<?xml version="1.0"'), true, `Missing XML header in ${rel}`);
    const lastClose = content.lastIndexOf('>');
    assert.equal(lastClose, content.length - 1, `Trailing characters after root tag in ${rel}`);
  }
});

test('browser shield, multi-tab browser, EasyList engine, media sniffer, and paste URL dialog are present', () => {
  const adBlock = read('app/src/main/java/com/turbodm/app/browser/AdBlockEngine.kt');
  const sniffer = read('app/src/main/java/com/turbodm/app/browser/MediaSniffer.kt');
  const blocker = read('app/src/main/java/com/turbodm/app/browser/PopupBlocker.kt');
  const interceptor = read('app/src/main/java/com/turbodm/app/browser/DownloadInterceptor.kt');
  const browser = read('app/src/main/java/com/turbodm/app/ui/screens/BrowserScreen.kt');
  const sheets = read('app/src/main/java/com/turbodm/app/ui/screens/BrowserSheets.kt');
  const addUrl = read('app/src/main/java/com/turbodm/app/ui/components/AddUrlDialog.kt');
  const captureSheet = read('app/src/main/java/com/turbodm/app/ui/components/DownloadCaptureSheet.kt');
  const downloads = read('app/src/main/java/com/turbodm/app/ui/screens/DownloadsScreen.kt');
  const storage = read('app/src/main/java/com/turbodm/app/engine/StorageSaver.kt');
  const settings = read('app/src/main/java/com/turbodm/app/ui/screens/SettingsScreen.kt');
  const viewModel = read('app/src/main/java/com/turbodm/app/ui/state/MainViewModel.kt');

  assert.equal(adBlock.includes('easylist.to/easylist/easylist.txt'), true);
  assert.equal(adBlock.includes('easylist.to/easylist/easyprivacy.txt'), true);
  assert.equal(adBlock.includes('pgl.yoyo.org'), true);
  assert.equal(adBlock.includes('StevenBlack/hosts'), true);
  assert.equal(sniffer.includes('fun sniffFromUrl('), true);

  assert.equal(blocker.includes('fun isAdOrTrackerUrl('), true);
  assert.equal(blocker.includes('fun isExternalAppScheme('), true);
  assert.equal(blocker.includes('fun emptyBlockedResponseForUrl('), true);
  assert.equal(blocker.includes('const val AD_SHIELD_JS'), true);
  assert.equal(blocker.includes('isUserGesture: Boolean = true'), true);

  assert.equal(interceptor.includes('fun isHttpUrl('), true);
  assert.equal(interceptor.includes('fun hasExplicitDownloadExtension('), true);

  assert.equal(browser.includes('onShowCustomView'), true);
  assert.equal(browser.includes('onReceivedSslError'), true);
  assert.equal(browser.includes('onReceivedError'), true);
  assert.equal(browser.includes('onJsAlert'), true);
  assert.equal(browser.includes('onShowFileChooser'), true);
  assert.equal(browser.includes('cleanMobileUserAgent'), true);
  assert.equal(browser.includes('setOnLongClickListener'), true);
  assert.equal(browser.includes('MediaSniffer.sniffFromUrl'), true);
  assert.equal(browser.includes('TabsBottomSheet'), true);
  assert.equal(browser.includes('SnifferBottomSheet'), true);
  assert.equal(browser.includes('BrowserHomeView'), true);

  assert.equal(sheets.includes('TurboDM Shield'), true);
  assert.equal(sheets.includes('Desktop site'), true);
  assert.equal(sheets.includes('Update Open-Source Filter Lists'), true);

  assert.equal(addUrl.includes('fun AddUrlDialog('), true);
  assert.equal(addUrl.includes('Paste URL'), true);
  assert.equal(downloads.includes('Add URL'), true);
  assert.equal(captureSheet.includes('Open in Browser'), true);
  assert.equal(storage.includes('resolveMimeType'), true);

  assert.equal(settings.includes('Ad & tracker blocker'), true);
  assert.equal(settings.includes('Update AdBlock Lists'), true);
  assert.equal(settings.includes('Block external app redirects'), true);
  assert.equal(viewModel.includes('_blockedAdsCount.update'), true);
  assert.equal(viewModel.includes('_blockedAppsCount.update'), true);
});

