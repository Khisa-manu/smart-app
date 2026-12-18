import { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, FolderTree, Image as ImageIcon, Search } from 'lucide-react';
import { buildZipBlob, ZipInputFile } from '../utils/zipExporter';

const rawModules = import.meta.glob(
  [
    '/android-app/**/*',
    '!/android-app/**/.gradle/**',
    '!/android-app/**/.kotlin/**',
    '!/android-app/**/build/**',
    '!/android-app/**/local.properties',
    '!/android-app/**/*.png',
    '!/android-app/**/*.jar',
  ],
  {
    query: '?raw',
    import: 'default',
    eager: true,
  }
) as Record<string, string>;

const binaryModules = import.meta.glob(
  [
    '/android-app/**/*.png',
    '/android-app/**/*.jar',
    '!/android-app/**/.gradle/**',
    '!/android-app/**/build/**',
  ],
  {
    query: '?url',
    import: 'default',
    eager: true,
  }
) as Record<string, string>;

interface AndroidFileEntry {
  path: string;
  shortName: string;
  section: string;
  content: string;
  lines: number;
  isBinary: boolean;
  isImage: boolean;
  binaryUrl?: string;
}

function resolveSection(path: string): string {
  if (
    path.endsWith('.kts') ||
    path.endsWith('.toml') ||
    path.endsWith('.properties') ||
    path.endsWith('gradlew') ||
    path.endsWith('gradlew.bat') ||
    path.endsWith('proguard-rules.pro') ||
    path.endsWith('.jar') ||
    path.endsWith('AndroidManifest.xml') ||
    path.includes('/res/') ||
    path.includes('SmartAppManagerApplication.kt') ||
    path.includes('/data/database/') ||
    path.includes('/data/preferences/') ||
    path.includes('/di/') ||
    path.includes('/ui/theme/') ||
    path.includes('PaperglowComponents.kt')
  ) {
    return 'Project & Resources';
  }
  if (path.includes('/scanner/') || path.includes('/domain/models/')) {
    return 'App Scanner';
  }
  if (path.includes('/monitoring/')) {
    return 'Activity Monitor';
  }
  if (path.includes('/safety/')) {
    return 'Safety Engine';
  }
  if (
    path.includes('UninstallManager.kt') ||
    path.includes('DisableManager.kt') ||
    path.includes('HideManager.kt') ||
    path.includes('FallbackOrchestrator.kt') ||
    path.includes('SmartDeviceAdminReceiver.kt')
  ) {
    return 'App Management';
  }
  if (path.includes('AdbManager.kt') || path.includes('RootManager.kt') || path.includes('/permissions/')) {
    return 'ADB, Root & Permissions';
  }
  return 'Screens & Tests';
}

export function AndroidSourceView() {
  const files = useMemo<AndroidFileEntry[]>(() => {
    const textEntries: AndroidFileEntry[] = Object.entries(rawModules).map(([fullPath, content]) => {
      const clean = fullPath.replace(/^\/android-app\//, '');
      const parts = clean.split('/');
      const text = typeof content === 'string' ? content : '';
      return {
        path: clean,
        shortName: parts[parts.length - 1],
        section: resolveSection(clean),
        content: text,
        lines: text ? text.split('\n').length : 0,
        isBinary: false,
        isImage: false,
      };
    });

    const binaryEntries: AndroidFileEntry[] = Object.entries(binaryModules).map(([fullPath, url]) => {
      const clean = fullPath.replace(/^\/android-app\//, '');
      const parts = clean.split('/');
      return {
        path: clean,
        shortName: parts[parts.length - 1],
        section: resolveSection(clean),
        content: '',
        lines: 0,
        isBinary: true,
        isImage: clean.toLowerCase().endsWith('.png'),
        binaryUrl: url,
      };
    });

    return [...textEntries, ...binaryEntries].sort(
      (a, b) => a.section.localeCompare(b.section) || a.path.localeCompare(b.path)
    );
  }, []);

  const [selectedPath, setSelectedPath] = useState<string>(
    files[0]?.path ?? 'app/build.gradle.kts'
  );
  const [search, setSearch] = useState('');
  const [sectionFilter, setSectionFilter] = useState<string>('ALL');
  const [copied, setCopied] = useState(false);
  const [exporting, setExporting] = useState(false);

  const sections = useMemo(() => {
    const unique = Array.from(new Set(files.map((f) => f.section)));
    return ['ALL', ...unique];
  }, [files]);

  const filteredFiles = useMemo(() => {
    return files.filter((f) => {
      const matchSection = sectionFilter === 'ALL' || f.section === sectionFilter;
      const matchQuery =
        !search.trim() ||
        f.path.toLowerCase().includes(search.toLowerCase()) ||
        (!f.isBinary && f.content.toLowerCase().includes(search.toLowerCase()));
      return matchSection && matchQuery;
    });
  }, [files, sectionFilter, search]);

  const activeFile =
    files.find((f) => f.path === selectedPath) ?? filteredFiles[0] ?? files[0];

  const handleCopy = async () => {
    if (!activeFile || activeFile.isBinary) return;
    await navigator.clipboard.writeText(activeFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  const handleDownloadZip = async () => {
    setExporting(true);
    try {
      const zipEntries: ZipInputFile[] = await Promise.all(
        files.map(async (f) => {
          if (f.isBinary && f.binaryUrl) {
            const response = await fetch(f.binaryUrl);
            const buffer = await response.arrayBuffer();
            return {
              path: `PaperglowAppManager/${f.path}`,
              content: new Uint8Array(buffer),
            };
          }
          return {
            path: `PaperglowAppManager/${f.path}`,
            content: f.content,
          };
        })
      );
      const blob = buildZipBlob(zipEntries);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'PaperglowAppManager-Android-Project.zip';
      a.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } finally {
      setExporting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-[#E8ECF4] dark:border-[#283148]">
        <div>
          <h2 className="text-xl font-semibold text-[#1E2538] dark:text-slate-100">
            Paperglow App Manager · Android Project
          </h2>
          <p className="text-sm text-slate-600 dark:text-slate-400 mt-1">
            {files.length} Kotlin, Compose, resource, icon &amp; Gradle wrapper files ready for Android Studio
          </p>
        </div>
        <button
          onClick={handleDownloadZip}
          disabled={exporting}
          className="inline-flex items-center gap-2 px-5 py-2.5 text-sm font-medium text-white bg-[#EC1D64] hover:bg-[#D41758] disabled:opacity-60 rounded-full transition-colors whitespace-nowrap shrink-0 shadow-sm"
        >
          <Download className="w-4 h-4" />
          {exporting ? 'Preparing Archive...' : 'Download Android Project (.zip)'}
        </button>
      </div>

      <div className="flex flex-wrap items-center gap-2">
        {sections.map((s) => (
          <button
            key={s}
            onClick={() => setSectionFilter(s)}
            className={`px-3 py-1.5 text-xs font-medium rounded-lg border transition-colors whitespace-nowrap shrink-0 ${
              sectionFilter === s
                ? 'bg-[#EC1D64] text-white border-[#EC1D64]'
                : 'bg-white text-slate-700 border-[#E8ECF4] hover:bg-slate-50 dark:bg-[#171C2B] dark:text-slate-300 dark:border-[#283148] dark:hover:bg-[#1E2538]'
            }`}
          >
            {s === 'ALL' ? `All Files (${files.length})` : s}
          </button>
        ))}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 border border-[#E8ECF4] dark:border-[#283148] rounded-2xl overflow-hidden bg-white dark:bg-[#171C2B] shadow-sm">
        <div className="lg:col-span-4 border-b lg:border-b-0 lg:border-r border-[#E8ECF4] dark:border-[#283148] flex flex-col max-h-[680px]">
          <div className="p-3 border-b border-[#E8ECF4] dark:border-[#283148]">
            <div className="relative">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search project files..."
                className="w-full pl-9 pr-3 py-2 text-xs bg-[#F5F6FA] dark:bg-[#0F131F] border border-[#E8ECF4] dark:border-[#283148] rounded-xl text-[#1E2538] dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-[#EC1D64]"
              />
            </div>
          </div>

          <div className="overflow-y-auto divide-y divide-slate-100 dark:divide-[#283148]/70">
            {filteredFiles.map((file) => {
              const active = activeFile?.path === file.path;
              return (
                <button
                  key={file.path}
                  onClick={() => setSelectedPath(file.path)}
                  className={`w-full text-left px-3.5 py-2.5 transition-colors flex items-start gap-2.5 ${
                    active
                      ? 'bg-[#FDE8EF]/70 dark:bg-[#3A1626]/60 text-[#EC1D64] dark:text-[#F43F7A]'
                      : 'hover:bg-slate-50 dark:hover:bg-[#1E2538]/60 text-slate-700 dark:text-slate-300'
                  }`}
                >
                  {file.isImage ? (
                    <ImageIcon className="w-4 h-4 mt-0.5 shrink-0 opacity-70" />
                  ) : (
                    <FileCode2 className="w-4 h-4 mt-0.5 shrink-0 opacity-70" />
                  )}
                  <div className="min-w-0 flex-1">
                    <div className="text-xs font-medium truncate">{file.shortName}</div>
                    <div className="text-[11px] text-slate-500 dark:text-slate-400 font-mono truncate">
                      {file.path}
                    </div>
                  </div>
                  <span className="text-[11px] font-mono tabular-nums text-slate-400 shrink-0">
                    {file.isBinary ? (file.isImage ? 'PNG' : 'BIN') : `${file.lines}L`}
                  </span>
                </button>
              );
            })}
            {filteredFiles.length === 0 && (
              <div className="p-6 text-center text-xs text-slate-500">
                No matching Android source files found.
              </div>
            )}
          </div>
        </div>

        <div className="lg:col-span-8 flex flex-col max-h-[680px]">
          {activeFile ? (
            <>
              <div className="px-4 py-3 border-b border-[#E8ECF4] dark:border-[#283148] flex items-center justify-between gap-4 bg-[#F5F6FA]/70 dark:bg-[#0F131F]">
                <div className="min-w-0">
                  <div className="flex items-center gap-2 text-xs text-slate-500 dark:text-slate-400">
                    <FolderTree className="w-3.5 h-3.5 shrink-0 text-[#EC1D64]" />
                    <span className="truncate">{activeFile.section}</span>
                  </div>
                  <div className="text-sm font-mono font-medium text-[#1E2538] dark:text-slate-100 truncate mt-0.5">
                    {activeFile.path}
                  </div>
                </div>
                {!activeFile.isBinary && (
                  <button
                    onClick={handleCopy}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] bg-white dark:bg-[#171C2B] rounded-lg text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-[#1E2538] transition-colors whitespace-nowrap shrink-0"
                  >
                    {copied ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                    {copied ? 'Copied' : 'Copy File'}
                  </button>
                )}
              </div>
              {activeFile.isBinary ? (
                <div className="p-8 flex-1 flex flex-col items-center justify-center bg-[#FAFBFD] dark:bg-[#0F131F] gap-4">
                  {activeFile.isImage && activeFile.binaryUrl ? (
                    <>
                      <div className="p-6 rounded-2xl border border-[#E8ECF4] dark:border-[#283148] bg-white dark:bg-[#171C2B] shadow-sm">
                        <img
                          src={activeFile.binaryUrl}
                          alt={activeFile.shortName}
                          className="w-24 h-24 object-contain"
                        />
                      </div>
                      <div className="text-xs text-slate-600 dark:text-slate-400 font-mono">
                        {activeFile.path}
                      </div>
                    </>
                  ) : (
                    <div className="text-center space-y-1">
                      <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100">
                        Binary Archive ({activeFile.shortName})
                      </div>
                      <div className="text-xs text-slate-500 dark:text-slate-400">
                        Included automatically in the downloadable Android project ZIP.
                      </div>
                    </div>
                  )}
                </div>
              ) : (
                <pre className="p-4 overflow-auto text-xs leading-relaxed font-mono text-slate-800 dark:text-slate-200 bg-[#FAFBFD] dark:bg-[#0F131F] flex-1">
                  <code>{activeFile.content}</code>
                </pre>
              )}
            </>
          ) : null}
        </div>
      </div>
    </div>
  );
}
