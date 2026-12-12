/* Shared utilities & self-contained ISO/IEC 18004 QR Code SVG generator for Diploma Study Hub Pages. */
(function () {
  'use strict';

  function resolveGitHubRepo() {
    const configured = typeof window.DSH_GITHUB_REPO === 'string' ? window.DSH_GITHUB_REPO.trim() : '';
    if (/^[a-zA-Z0-9_.-]+\/[a-zA-Z0-9_.-]+$/.test(configured)) {
      return configured;
    }
    const host = (window.location && window.location.hostname) || '';
    if (host.toLowerCase().endsWith('.github.io')) {
      const owner = host.slice(0, -'.github.io'.length);
      const repo = (window.location.pathname || '').split('/').filter(Boolean)[0] || '';
      const candidate = owner && repo ? `${owner}/${repo}` : '';
      if (/^[a-zA-Z0-9_.-]+\/[a-zA-Z0-9_.-]+$/.test(candidate)) {
        return candidate;
      }
    }
    return '';
  }

  function isTrustedGitHubUrl(rawUrl) {
    try {
      const parsed = new URL(rawUrl);
      if (parsed.protocol !== 'https:') return false;
      const h = parsed.hostname.toLowerCase();
      return h === 'github.com' || h.endsWith('.githubusercontent.com');
    } catch {
      return false;
    }
  }

  function formatBytes(bytes) {
    if (!Number.isFinite(bytes) || bytes <= 0) return '—';
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  function formatDate(isoString) {
    if (!isoString) return '—';
    const d = new Date(isoString);
    if (Number.isNaN(d.getTime())) return '—';
    return d.toLocaleDateString('en-IN', { year: 'numeric', month: 'short', day: 'numeric' });
  }

  function getPreloadedReleases() {
    if (Array.isArray(window.DSH_PRELOADED_RELEASES)) {
      return window.DSH_PRELOADED_RELEASES.filter((r) => r && !r.draft);
    }
    return [];
  }

  function getPagesUpdatedAt() {
    return typeof window.DSH_PAGES_UPDATED_AT === 'string' ? window.DSH_PAGES_UPDATED_AT : '';
  }

  async function fetchReleases(repo, perPage = 30) {
    const preloaded = getPreloadedReleases();
    if (!repo) return preloaded;

    try {
      const res = await fetch(`https://api.github.com/repos/${repo}/releases?per_page=${perPage}`, {
        headers: { Accept: 'application/vnd.github+json' },
        cache: 'no-store'
      });
      if (res.ok) {
        const list = await res.json();
        if (Array.isArray(list)) {
          const live = list.filter((r) => r && !r.draft);
          if (live.length > 0 || preloaded.length === 0) {
            return live;
          }
        }
      }
    } catch {
      // Network offline or GitHub API rate-limited: fall back to synced snapshot.
    }
    return preloaded;
  }

  function copyText(text, buttonEl, label) {
    const done = () => {
      if (!buttonEl) return;
      const prev = buttonEl.textContent;
      buttonEl.textContent = label || 'Copied!';
      setTimeout(() => {
        buttonEl.textContent = prev;
      }, 1800);
    };
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(done).catch(() => fallbackCopy(text, done));
    } else {
      fallbackCopy(text, done);
    }
  }

  function fallbackCopy(text, cb) {
    const ta = document.createElement('textarea');
    ta.value = text;
    ta.style.position = 'fixed';
    ta.style.opacity = '0';
    document.body.appendChild(ta);
    ta.select();
    try {
      document.execCommand('copy');
      cb();
    } finally {
      document.body.removeChild(ta);
    }
  }

  /* ------------------------------------------------------------------
   * Compact Self-Contained QR Code Encoder (Byte Mode, ECC Level L, V1-V10)
   * Supports up to 271 UTF-8 bytes with zero external network calls.
   * ------------------------------------------------------------------ */
  const GF_EXP = new Uint8Array(512);
  const GF_LOG = new Uint8Array(256);
  (function initGalois() {
    let x = 1;
    for (let i = 0; i < 255; i++) {
      GF_EXP[i] = x;
      GF_LOG[x] = i;
      x <<= 1;
      if (x & 0x100) x ^= 0x11d;
    }
    for (let i = 255; i < 512; i++) GF_EXP[i] = GF_EXP[i - 255];
  })();

  function gfMul(a, b) {
    return a === 0 || b === 0 ? 0 : GF_EXP[GF_LOG[a] + GF_LOG[b]];
  }

  function rsGeneratorPoly(degree) {
    let poly = [1];
    for (let i = 0; i < degree; i++) {
      const next = new Array(poly.length + 1).fill(0);
      const factor = GF_EXP[i];
      for (let j = 0; j < poly.length; j++) {
        next[j] ^= poly[j];
        next[j + 1] ^= gfMul(poly[j], factor);
      }
      poly = next;
    }
    return poly;
  }

  function rsRemainder(data, ecLen) {
    const gen = rsGeneratorPoly(ecLen);
    const res = new Uint8Array(ecLen);
    for (let i = 0; i < data.length; i++) {
      const factor = data[i] ^ res[0];
      for (let j = 0; j < ecLen - 1; j++) res[j] = res[j + 1];
      res[ecLen - 1] = 0;
      for (let j = 0; j < ecLen; j++) res[j] ^= gfMul(gen[j + 1], factor);
    }
    return res;
  }

  // [version, totalDataCodewords, ecPerBlock, [[blockCount, dataPerBlock], ...], alignmentCenters]
  const QR_VERSIONS_L = [
    null,
    [1, 19, 7, [[1, 19]], []],
    [2, 34, 10, [[1, 34]], [6, 18]],
    [3, 55, 15, [[1, 55]], [6, 22]],
    [4, 80, 20, [[1, 80]], [6, 26]],
    [5, 108, 26, [[1, 108]], [6, 30]],
    [6, 136, 18, [[2, 68]], [6, 34]],
    [7, 156, 20, [[2, 78]], [6, 22, 38]],
    [8, 194, 24, [[2, 97]], [6, 24, 42]],
    [9, 232, 30, [[2, 116]], [6, 26, 46]],
    [10, 274, 18, [[2, 68], [2, 69]], [6, 28, 50]]
  ];

  // Precomputed 15-bit format strings for ECC Level L (01) and masks 0..7
  const FORMAT_BITS_L = [
    0x77c4, 0x72f3, 0x7daa, 0x789d, 0x662f, 0x6318, 0x6c41, 0x6976
  ];

  // Precomputed 18-bit version info strings for versions 7..10
  const VERSION_BITS = {
    7: 0x07c94,
    8: 0x085bc,
    9: 0x09a99,
    10: 0x0a4d3
  };

  function encodeUtf8(str) {
    if (typeof TextEncoder !== 'undefined') {
      return Array.from(new TextEncoder().encode(str));
    }
    const out = [];
    for (let i = 0; i < str.length; i++) {
      out.push(str.charCodeAt(i) & 0xff);
    }
    return out;
  }

  function makeQrMatrix(text) {
    const bytes = encodeUtf8(text);
    let spec = null;
    for (let v = 1; v < QR_VERSIONS_L.length; v++) {
      const countBits = v <= 9 ? 8 : 16;
      const capacityBytes = Math.floor((QR_VERSIONS_L[v][1] * 8 - 4 - countBits) / 8);
      if (bytes.length <= capacityBytes) {
        spec = QR_VERSIONS_L[v];
        break;
      }
    }
    if (!spec) {
      throw new Error('QR payload exceeds supported length (max 271 bytes)');
    }

    const [version, totalDataCw, ecPerBlock, blockGroups, alignCenters] = spec;
    const size = version * 4 + 17;

    // 1. Build bit stream: Byte Mode (0100) + length + payload + terminator + padding
    const bits = [];
    const pushBits = (val, len) => {
      for (let i = len - 1; i >= 0; i--) bits.push((val >>> i) & 1);
    };
    pushBits(0b0100, 4);
    pushBits(bytes.length, version <= 9 ? 8 : 16);
    for (const b of bytes) pushBits(b, 8);
    const totalBits = totalDataCw * 8;
    const termLen = Math.min(4, totalBits - bits.length);
    for (let i = 0; i < termLen; i++) bits.push(0);
    while (bits.length % 8 !== 0) bits.push(0);

    const dataCw = [];
    for (let i = 0; i < bits.length; i += 8) {
      let byte = 0;
      for (let j = 0; j < 8; j++) byte = (byte << 1) | bits[i + j];
      dataCw.push(byte);
    }
    let padToggle = 0;
    while (dataCw.length < totalDataCw) {
      dataCw.push(padToggle === 0 ? 0xec : 0x11);
      padToggle ^= 1;
    }

    // 2. Split blocks & interleave data + Reed-Solomon ECC
    const dataBlocks = [];
    const ecBlocks = [];
    let offset = 0;
    for (const [count, dcw] of blockGroups) {
      for (let b = 0; b < count; b++) {
        const block = dataCw.slice(offset, offset + dcw);
        offset += dcw;
        dataBlocks.push(block);
        ecBlocks.push(Array.from(rsRemainder(block, ecPerBlock)));
      }
    }
    const finalCw = [];
    const maxDataLen = Math.max(...dataBlocks.map((b) => b.length));
    for (let i = 0; i < maxDataLen; i++) {
      for (const b of dataBlocks) if (i < b.length) finalCw.push(b[i]);
    }
    for (let i = 0; i < ecPerBlock; i++) {
      for (const e of ecBlocks) finalCw.push(e[i]);
    }

    // 3. Place function patterns
    const modules = Array.from({ length: size }, () => new Uint8Array(size));
    const isFunc = Array.from({ length: size }, () => new Uint8Array(size));

    const setFunc = (r, c, val) => {
      if (r >= 0 && r < size && c >= 0 && c < size) {
        modules[r][c] = val ? 1 : 0;
        isFunc[r][c] = 1;
      }
    };

    const drawFinder = (r0, c0) => {
      for (let dr = -1; dr <= 7; dr++) {
        for (let dc = -1; dc <= 7; dc++) {
          const r = r0 + dr;
          const c = c0 + dc;
          if (r < 0 || r >= size || c < 0 || c >= size) continue;
          const inside = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6;
          const dark = inside && (
            dr === 0 || dr === 6 || dc === 0 || dc === 6 ||
            (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4)
          );
          setFunc(r, c, dark ? 1 : 0);
        }
      }
    };
    drawFinder(0, 0);
    drawFinder(0, size - 7);
    drawFinder(size - 7, 0);

    // Timing patterns
    for (let i = 8; i < size - 8; i++) {
      setFunc(6, i, i % 2 === 0 ? 1 : 0);
      setFunc(i, 6, i % 2 === 0 ? 1 : 0);
    }

    // Alignment patterns
    for (let i = 0; i < alignCenters.length; i++) {
      for (let j = 0; j < alignCenters.length; j++) {
        const cr = alignCenters[i];
        const cc = alignCenters[j];
        if ((i === 0 && j === 0) || (i === 0 && j === alignCenters.length - 1) || (i === alignCenters.length - 1 && j === 0)) {
          continue;
        }
        for (let dr = -2; dr <= 2; dr++) {
          for (let dc = -2; dc <= 2; dc++) {
            const dark = Math.max(Math.abs(dr), Math.abs(dc)) !== 1;
            setFunc(cr + dr, cc + dc, dark ? 1 : 0);
          }
        }
      }
    }

    // Reserve format & dark module
    for (let i = 0; i <= 8; i++) {
      if (i !== 6) {
        setFunc(8, i, 0);
        setFunc(i, 8, 0);
      }
    }
    for (let i = size - 8; i < size; i++) {
      setFunc(8, i, 0);
      setFunc(i, 8, 0);
    }
    setFunc(size - 8, 8, 1);

    // Version info for v >= 7
    if (version >= 7 && VERSION_BITS[version]) {
      const vb = VERSION_BITS[version];
      for (let i = 0; i < 18; i++) {
        const bit = (vb >>> i) & 1;
        const r = Math.floor(i / 3);
        const c = size - 11 + (i % 3);
        setFunc(r, c, bit);
        setFunc(c, r, bit);
      }
    }

    // 4. Place data bits zig-zag
    let bitIdx = 0;
    const totalCodeBits = finalCw.length * 8;
    for (let right = size - 1; right >= 1; right -= 2) {
      if (right === 6) right = 5;
      const upward = ((right + 1) & 2) === 0;
      for (let vert = 0; vert < size; vert++) {
        const r = upward ? size - 1 - vert : vert;
        for (let j = 0; j < 2; j++) {
          const c = right - j;
          if (!isFunc[r][c]) {
            let dark = 0;
            if (bitIdx < totalCodeBits) {
              dark = (finalCw[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1;
              bitIdx++;
            }
            modules[r][c] = dark;
          }
        }
      }
    }

    // 5. Evaluate masks 0..7 and pick lowest penalty
    const maskFn = [
      (r, c) => (r + c) % 2 === 0,
      (r) => r % 2 === 0,
      (_, c) => c % 3 === 0,
      (r, c) => (r + c) % 3 === 0,
      (r, c) => (Math.floor(r / 2) + Math.floor(c / 3)) % 2 === 0,
      (r, c) => ((r * c) % 2) + ((r * c) % 3) === 0,
      (r, c) => (((r * c) % 2) + ((r * c) % 3)) % 2 === 0,
      (r, c) => (((r + c) % 2) + ((r * c) % 3)) % 2 === 0
    ];

    function applyFormat(grid, mask) {
      const fb = FORMAT_BITS_L[mask];
      for (let i = 0; i <= 5; i++) grid[8][i] = (fb >>> (14 - i)) & 1;
      grid[8][7] = (fb >>> 8) & 1;
      grid[8][8] = (fb >>> 7) & 1;
      grid[7][8] = (fb >>> 6) & 1;
      for (let i = 9; i < 15; i++) grid[14 - i][8] = (fb >>> (14 - i)) & 1;

      for (let i = 0; i < 8; i++) grid[8][size - 1 - i] = (fb >>> i) & 1;
      for (let i = 0; i < 7; i++) grid[size - 7 + i][8] = (fb >>> (14 - i)) & 1;
      grid[size - 8][8] = 1;
    }

    function penaltyScore(grid) {
      let score = 0;
      let darkCount = 0;
      for (let r = 0; r < size; r++) {
        let runColor = grid[r][0];
        let runLen = 1;
        for (let c = 1; c < size; c++) {
          if (grid[r][c] === runColor) {
            runLen++;
          } else {
            if (runLen >= 5) score += 3 + (runLen - 5);
            runColor = grid[r][c];
            runLen = 1;
          }
        }
        if (runLen >= 5) score += 3 + (runLen - 5);
      }
      for (let c = 0; c < size; c++) {
        let runColor = grid[0][c];
        let runLen = 1;
        for (let r = 1; r < size; r++) {
          if (grid[r][c] === runColor) {
            runLen++;
          } else {
            if (runLen >= 5) score += 3 + (runLen - 5);
            runColor = grid[r][c];
            runLen = 1;
          }
        }
        if (runLen >= 5) score += 3 + (runLen - 5);
      }
      for (let r = 0; r < size - 1; r++) {
        for (let c = 0; c < size - 1; c++) {
          const sum = grid[r][c] + grid[r][c + 1] + grid[r + 1][c] + grid[r + 1][c + 1];
          if (sum === 0 || sum === 4) score += 3;
        }
      }
      for (let r = 0; r < size; r++) {
        for (let c = 0; c < size; c++) darkCount += grid[r][c];
      }
      const k = Math.floor(Math.abs(darkCount * 20 - size * size * 10) / (size * size));
      score += k * 10;
      return score;
    }

    let bestGrid = null;
    let bestScore = Infinity;
    for (let m = 0; m < 8; m++) {
      const candidate = modules.map((row, r) => {
        const copy = new Uint8Array(row);
        for (let c = 0; c < size; c++) {
          if (!isFunc[r][c] && maskFn[m](r, c)) copy[c] ^= 1;
        }
        return copy;
      });
      applyFormat(candidate, m);
      const s = penaltyScore(candidate);
      if (s < bestScore) {
        bestScore = s;
        bestGrid = candidate;
      }
    }
    return bestGrid;
  }

  function buildQrSvgElement(text, foregroundColor = '#0b2545') {
    const matrix = makeQrMatrix(text);
    const size = matrix.length;
    const quiet = 4;
    const full = size + quiet * 2;
    const ns = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(ns, 'svg');
    svg.setAttribute('viewBox', `0 0 ${full} ${full}`);
    svg.setAttribute('role', 'img');
    svg.setAttribute('aria-label', 'Scannable QR code for Diploma Study Hub');
    svg.setAttribute('shape-rendering', 'crispEdges');

    const bg = document.createElementNS(ns, 'rect');
    bg.setAttribute('width', String(full));
    bg.setAttribute('height', String(full));
    bg.setAttribute('fill', '#ffffff');
    svg.appendChild(bg);

    let d = '';
    for (let r = 0; r < size; r++) {
      for (let c = 0; c < size; c++) {
        if (matrix[r][c]) {
          d += `M${c + quiet},${r + quiet}h1v1h-1z`;
        }
      }
    }
    const path = document.createElementNS(ns, 'path');
    path.setAttribute('d', d);
    path.setAttribute('fill', foregroundColor);
    svg.appendChild(path);
    return svg;
  }

  function downloadSvg(svgElement, filename) {
    if (!svgElement) return;
    const serializer = new XMLSerializer();
    const source = '<?xml version="1.0" encoding="UTF-8"?>\n' + serializer.serializeToString(svgElement);
    const blob = new Blob([source], { type: 'image/svg+xml;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename || 'diploma-study-hub-qr.svg';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  }

  function initRevealAnimations() {
    const els = document.querySelectorAll('.reveal');
    if (!els.length) return;
    if (typeof IntersectionObserver === 'undefined' ||
        (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)) {
      els.forEach((el) => el.classList.add('is-visible'));
      return;
    }
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add('is-visible');
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12, rootMargin: '0px 0px -30px 0px' }
    );
    els.forEach((el) => observer.observe(el));
  }

  const PUBLIC_STATUS_ENDPOINT =
    'https://firestore.googleapis.com/v1/projects/gen-lang-client-0916654373/databases/ai-studio-android-diplomas-8fd53a9a-c50e-481a-ba53-680facfdb5fd/documents/appConfig/public';

  async function fetchPublicAppStatus() {
    const fallback = { shareInviteEnabled: true, webDownloadEnabled: true, maintenanceMode: false };
    try {
      const res = await fetch(PUBLIC_STATUS_ENDPOINT, {
        headers: { Accept: 'application/json' },
        cache: 'no-store'
      });
      if (!res.ok) return fallback;
      const payload = await res.json();
      const fields = payload && payload.fields ? payload.fields : null;
      if (!fields) return fallback;
      const shareInviteEnabled =
        fields.shareInviteEnabled && typeof fields.shareInviteEnabled.booleanValue === 'boolean'
          ? fields.shareInviteEnabled.booleanValue
          : true;
      const webDownloadEnabled =
        fields.webDownloadEnabled && typeof fields.webDownloadEnabled.booleanValue === 'boolean'
          ? fields.webDownloadEnabled.booleanValue
          : true;
      const maintenanceMode =
        fields.maintenanceMode && typeof fields.maintenanceMode.booleanValue === 'boolean'
          ? fields.maintenanceMode.booleanValue
          : false;
      return { shareInviteEnabled, webDownloadEnabled, maintenanceMode };
    } catch {
      return fallback;
    }
  }

  function findBestApkRelease(releases) {
    if (!Array.isArray(releases) || releases.length === 0) return null;
    const withApk = (r) => {
      if (!r || r.draft || !Array.isArray(r.assets)) return null;
      const apkAsset = r.assets.find(
        (a) => a && typeof a.name === 'string' && a.name.toLowerCase().endsWith('.apk') && isTrustedGitHubUrl(a.browser_download_url)
      );
      return apkAsset ? { release: r, apkAsset } : null;
    };
    for (const rel of releases) {
      if (rel && !rel.prerelease) {
        const match = withApk(rel);
        if (match) return match;
      }
    }
    for (const rel of releases) {
      const match = withApk(rel);
      if (match) return match;
    }
    return null;
  }

  function isDirectApkAssetUrl(rawUrl) {
    if (!isTrustedGitHubUrl(rawUrl)) return false;
    try {
      const parsed = new URL(rawUrl);
      return parsed.pathname.toLowerCase().endsWith('.apk');
    } catch {
      return false;
    }
  }

  function triggerApkDownload(apkUrl) {
    if (!isDirectApkAssetUrl(apkUrl)) return false;
    window.location.assign(apkUrl);
    return true;
  }

  function resolveBaseWebsiteUrl() {
    if (window.location && window.location.origin && window.location.origin !== 'null') {
      const path = (window.location.pathname || '/').replace(/[^/]*\.html?$/i, '');
      const normalizedPath = path.endsWith('/') ? path : `${path}/`;
      return `${window.location.origin}${normalizedPath}`;
    }
    const repo = resolveGitHubRepo();
    if (repo) {
      const [owner, name] = repo.split('/');
      return `https://${owner.toLowerCase()}.github.io/${name}/`;
    }
    return '';
  }

  function resolveDirectDownloadPageUrl(refCode) {
    const base = resolveBaseWebsiteUrl();
    if (!base) return '';
    const cleanRef = typeof refCode === 'string' ? refCode.trim().replace(/[^A-Za-z0-9_-]/g, '') : '';
    return cleanRef ? `${base}download.html?ref=${encodeURIComponent(cleanRef)}` : `${base}download.html`;
  }

  window.DSH = {
    resolveGitHubRepo,
    isTrustedGitHubUrl,
    formatBytes,
    formatDate,
    getPreloadedReleases,
    getPagesUpdatedAt,
    fetchReleases,
    fetchPublicAppStatus,
    findBestApkRelease,
    triggerApkDownload,
    resolveBaseWebsiteUrl,
    resolveDirectDownloadPageUrl,
    copyText,
    makeQrMatrix,
    buildQrSvgElement,
    downloadSvg,
    initRevealAnimations
  };
})();
