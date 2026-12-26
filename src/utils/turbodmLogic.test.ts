import test from 'node:test';
import assert from 'node:assert/strict';
import {
  advanceDownloadTick,
  classifyFileGroup,
  createChunkPlan,
  detectCategory,
  formatBytes,
  formatEta,
  formatSpeed,
  resolveAddressOrSearch,
  type SimDownload,
} from './turbodmLogic';

test('detectCategory sorts files into TurboDM folders accurately', () => {
  assert.equal(detectCategory('movie.mkv'), 'Videos');
  assert.equal(detectCategory('album.flac'), 'Music');
  assert.equal(detectCategory('turbodm-release.apk'), 'APKs');
  assert.equal(detectCategory('manual.pdf'), 'Documents');
  assert.equal(detectCategory('android-studio.tar.gz'), 'Archives');
  assert.equal(detectCategory('weights.bin'), 'Other');
});

test('createChunkPlan splits total bytes into exact contiguous non-overlapping ranges', () => {
  const total = 100 * 1024 * 1024 + 13;
  const chunks = createChunkPlan(total, 32, 0);
  assert.equal(chunks.length, 32);
  assert.equal(chunks[0].startByte, 0);
  assert.equal(chunks[chunks.length - 1].endByte, total - 1);
  for (let i = 1; i < chunks.length; i++) {
    assert.equal(chunks[i].startByte, chunks[i - 1].endByte + 1);
  }
});

test('createChunkPlan caps chunks for tiny files', () => {
  const chunks = createChunkPlan(128 * 1024, 32, 0);
  assert.equal(chunks.length, 2);
});

test('advanceDownloadTick honors speed limit and transitions to completed', () => {
  const total = 2 * 1024 * 1024;
  const task: SimDownload = {
    id: 't1',
    fileName: 'sample.zip',
    url: 'https://example.com/sample.zip',
    category: 'Archives',
    totalBytes: total,
    downloadedBytes: 0,
    connections: 16,
    supportsRanges: true,
    status: 'downloading',
    speedBytesPerSec: 0,
    chunks: createChunkPlan(total, 16, 0),
    createdAt: 0,
  };

  const stepped = advanceDownloadTick(task, 0.5, 1024, 1);
  assert.ok(stepped.downloadedBytes > 0);
  assert.ok(stepped.speedBytesPerSec <= 1.5 * 1024 * 1024);

  let current = stepped;
  for (let i = 0; i < 20 && current.status === 'downloading'; i++) {
    current = advanceDownloadTick(current, 1, 0, 1);
  }
  assert.equal(current.status, 'completed');
  assert.equal(current.downloadedBytes, total);
});

test('formatting helpers return clean readable units', () => {
  assert.equal(formatBytes(-1), 'Unknown size');
  assert.equal(formatBytes(512), '512 B');
  assert.equal(formatBytes(2048), '2.0 KB');
  assert.equal(formatBytes(5 * 1024 * 1024), '5.00 MB');
  assert.equal(formatSpeed(0), '0 KB/s');
  assert.equal(formatSpeed(2048 * 1024), '2.00 MB/s');
  assert.equal(formatEta(125 * 1024, 1024), '2m 05s');
});

test('resolveAddressOrSearch converts domains to https and queries to Google Search', () => {
  assert.equal(resolveAddressOrSearch('github.com/android'), 'https://github.com/android');
  assert.equal(resolveAddressOrSearch('http://example.com'), 'http://example.com');
  assert.equal(
    resolveAddressOrSearch('ubuntu iso download'),
    'https://www.google.com/search?q=ubuntu%20iso%20download'
  );
});

test('classifyFileGroup categorizes Android project paths cleanly', () => {
  assert.equal(classifyFileGroup('.github/workflows/build-apk.yml'), 'GitHub Actions CI');
  assert.equal(classifyFileGroup('app/src/main/java/com/turbodm/app/engine/DownloadEngine.kt'), 'Download Engine');
  assert.equal(classifyFileGroup('app/src/main/java/com/turbodm/app/ui/screens/BrowserScreen.kt'), 'Compose UI');
  assert.equal(classifyFileGroup('gradle/libs.versions.toml'), 'Gradle & Build');
});
