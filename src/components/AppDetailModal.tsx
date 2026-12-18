import { useState } from 'react';
import { AlertTriangle, CheckCircle2, Lock, RotateCcw, Shield, ShieldCheck, X } from 'lucide-react';
import { AppRecord, PrivilegeState, SafetyEvaluation } from '../types/android';
import { simulateThirteenStepFallback } from '../utils/safetyEngine';

interface AppDetailModalProps {
  app: AppRecord | null;
  safety: SafetyEvaluation | null;
  privileges: PrivilegeState;
  onClose: () => void;
  onExecuteAction: (
    app: AppRecord,
    action:
      | 'UNINSTALL_NORMAL'
      | 'UNINSTALL_ADB_USER'
      | 'UNINSTALL_ROOT'
      | 'DISABLE'
      | 'LAUNCHER_HIDE'
      | 'SUSPEND_PACKAGE'
      | 'RESTORE'
      | 'RUN_FALLBACK'
  ) => void;
}

const SENSITIVE_MARKERS = ['CAMERA', 'RECORD_AUDIO', 'LOCATION', 'CONTACTS', 'SMS', 'CALL', 'ALERT_WINDOW', 'INSTALL_PACKAGES'];

export function AppDetailModal({
  app,
  safety,
  privileges,
  onClose,
  onExecuteAction,
}: AppDetailModalProps) {
  const [tab, setTab] = useState<'overview' | 'permissions' | 'fallback'>('overview');

  if (!app || !safety) return null;

  const fallbackPreview = simulateThirteenStepFallback(app, safety, privileges);
  const isManaged = app.isDisabled || app.isHidden || app.isSuspended || app.isRemovedForUser;

  return (
    <div
      className="fixed inset-0 z-50 bg-[#1E2538]/40 dark:bg-black/60 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="app-detail-title"
    >
      <div className="w-full max-w-2xl max-h-[90vh] overflow-y-auto bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl shadow-xl">
        <div className="px-6 py-4 border-b border-[#E8ECF4] dark:border-[#283148] flex items-start justify-between gap-4">
          <div>
            <h3 id="app-detail-title" className="text-lg font-semibold text-[#1E2538] dark:text-slate-100">
              {app.appName}
            </h3>
            <p className="text-xs font-mono text-slate-500 dark:text-slate-400 mt-0.5">
              {app.packageName} · v{app.versionName}
            </p>
          </div>
          <button
            onClick={onClose}
            aria-label="Close application details"
            className="p-2 rounded-lg text-slate-500 hover:text-[#1E2538] hover:bg-slate-100 dark:hover:text-slate-100 dark:hover:bg-[#1E2538]"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="px-6 pt-4 flex items-center gap-2 border-b border-[#E8ECF4] dark:border-[#283148] pb-3">
          {(
            [
              ['overview', 'Application Details'],
              ['permissions', `Permissions (${app.requestedPermissions.length})`],
              ['fallback', 'Action Preview'],
            ] as const
          ).map(([key, label]) => (
            <button
              key={key}
              onClick={() => setTab(key)}
              className={`px-3 py-1.5 text-xs font-medium rounded-lg transition-colors whitespace-nowrap ${
                tab === key
                  ? 'bg-[#FDE8EF] text-[#EC1D64] dark:bg-[#3A1626] dark:text-[#F43F7A]'
                  : 'text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-[#1E2538]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <div className="p-6 space-y-5">
          {tab === 'overview' && (
            <>
              <div className="flex items-start gap-3 pb-5 border-b border-[#E8ECF4] dark:border-[#283148]">
                {safety.riskLevel === 'RED_PROTECTED' ? (
                  <Lock className="w-5 h-5 text-red-600 dark:text-red-400 shrink-0 mt-0.5" />
                ) : safety.riskLevel === 'YELLOW_CAUTION' ? (
                  <AlertTriangle className="w-5 h-5 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
                ) : (
                  <ShieldCheck className="w-5 h-5 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                )}
                <div className="space-y-1">
                  <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100">
                    {safety.riskLevel === 'RED_PROTECTED'
                      ? 'Protected System App'
                      : safety.riskLevel === 'YELLOW_CAUTION'
                      ? 'Caution'
                      : 'Safe Candidate'}
                  </div>
                  <p className="text-sm text-slate-600 dark:text-slate-300">{safety.safetyReason}</p>
                  <p className="text-xs text-slate-500 dark:text-slate-400">
                    {safety.dependencyInformation} · {safety.manufacturerNotes}
                  </p>
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                <div>
                  <div className="text-slate-500 dark:text-slate-400">Classification</div>
                  <div className="font-medium text-[#1E2538] dark:text-slate-100 mt-0.5">
                    {safety.originCategory.replace(/_/g, ' ')}
                  </div>
                </div>
                <div>
                  <div className="text-slate-500 dark:text-slate-400">Installation Source</div>
                  <div className="font-mono text-[#1E2538] dark:text-slate-100 mt-0.5">
                    {app.installationSource ?? 'System Partition / Preloaded'}
                  </div>
                </div>
                <div>
                  <div className="text-slate-500 dark:text-slate-400">Launch Activity</div>
                  <div className="font-mono text-[#1E2538] dark:text-slate-100 mt-0.5 truncate">
                    {app.launchActivityName ?? 'None (Headless service or provider)'}
                  </div>
                </div>
                <div>
                  <div className="text-slate-500 dark:text-slate-400">Installed / Updated</div>
                  <div className="font-mono tabular-nums text-[#1E2538] dark:text-slate-100 mt-0.5">
                    {new Date(app.firstInstallTime).toLocaleDateString()} · {new Date(app.lastUpdateTime).toLocaleDateString()}
                  </div>
                </div>
              </div>
            </>
          )}

          {tab === 'permissions' && (
            <div className="space-y-3">
              <p className="text-xs text-slate-600 dark:text-slate-400">
                Permissions requested by <span className="font-mono">{app.packageName}</span>.
              </p>
              <div className="divide-y divide-slate-100 dark:divide-[#283148] border border-[#E8ECF4] dark:border-[#283148] rounded-xl">
                {app.requestedPermissions.length > 0 ? (
                  app.requestedPermissions.map((perm) => {
                    const sensitive = SENSITIVE_MARKERS.some((m) => perm.includes(m));
                    return (
                      <div key={perm} className="px-4 py-3 flex items-center gap-3">
                        <Shield
                          className={`w-4 h-4 shrink-0 ${
                            sensitive ? 'text-amber-600 dark:text-amber-400' : 'text-[#EC1D64]'
                          }`}
                        />
                        <div className="min-w-0">
                          <div className="text-xs font-semibold text-[#1E2538] dark:text-slate-100">
                            {perm.split('.').pop()}
                          </div>
                          <div className="text-[11px] font-mono text-slate-500 dark:text-slate-400 truncate">
                            {perm}
                          </div>
                        </div>
                      </div>
                    );
                  })
                ) : (
                  <div className="p-4 text-xs text-slate-500">No runtime permissions declared.</div>
                )}
              </div>
            </div>
          )}

          {tab === 'fallback' && (
            <div className="space-y-2 text-xs border border-[#E8ECF4] dark:border-[#283148] rounded-xl p-4 bg-[#F5F6FA]/60 dark:bg-[#0F131F]">
              {fallbackPreview.steps.map((s) => (
                <div key={s.step} className="flex items-start gap-2">
                  <span className="font-mono tabular-nums text-slate-500 w-6 shrink-0">
                    {s.step}.
                  </span>
                  <span className="font-medium text-[#1E2538] dark:text-slate-200 shrink-0">
                    {s.title}:
                  </span>
                  <span className="text-slate-600 dark:text-slate-400">{s.detail}</span>
                </div>
              ))}
            </div>
          )}

          <div className="flex flex-wrap items-center gap-2 pt-2 border-t border-[#E8ECF4] dark:border-[#283148]">
            {isManaged ? (
              <button
                onClick={() => onExecuteAction(app, 'RESTORE')}
                className="inline-flex items-center gap-1.5 px-5 py-2.5 text-xs font-medium bg-[#EC1D64] hover:bg-[#D41758] text-white rounded-full transition-colors"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Restore Application State
              </button>
            ) : (
              <>
                {!safety.isEssentialProtected && (
                  <button
                    onClick={() => onExecuteAction(app, 'RUN_FALLBACK')}
                    className="inline-flex items-center gap-1.5 px-5 py-2.5 text-xs font-medium bg-[#EC1D64] hover:bg-[#D41758] text-white rounded-full transition-colors"
                  >
                    <CheckCircle2 className="w-3.5 h-3.5" />
                    Recommended Action
                  </button>
                )}
                {safety.canUninstallNormal && (
                  <button
                    onClick={() => onExecuteAction(app, 'UNINSTALL_NORMAL')}
                    className="px-3.5 py-2 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl text-[#1E2538] dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-[#1E2538]"
                  >
                    {app.isUpdatedSystemApp ? 'Uninstall Updates' : 'Uninstall'}
                  </button>
                )}
                {safety.canUninstallAdb && privileges.isAdbAuthorized && (
                  <button
                    onClick={() => onExecuteAction(app, 'UNINSTALL_ADB_USER')}
                    className="px-3.5 py-2 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl text-[#1E2538] dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-[#1E2538]"
                  >
                    Remove via ADB
                  </button>
                )}
                {safety.canDisable && (
                  <button
                    onClick={() => onExecuteAction(app, 'DISABLE')}
                    className="px-3.5 py-2 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl text-[#1E2538] dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-[#1E2538]"
                  >
                    Disable App
                  </button>
                )}
                {safety.canHideInLauncher && (
                  <button
                    onClick={() => onExecuteAction(app, 'LAUNCHER_HIDE')}
                    className="px-3.5 py-2 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl text-[#1E2538] dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-[#1E2538]"
                  >
                    Hide in Launcher
                  </button>
                )}
                {safety.canSuspendDeviceOwner && privileges.isDeviceOwner && (
                  <button
                    onClick={() => onExecuteAction(app, 'SUSPEND_PACKAGE')}
                    className="px-3.5 py-2 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl text-[#1E2538] dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-[#1E2538]"
                  >
                    Suspend App
                  </button>
                )}
                {!safety.isEssentialProtected && privileges.isRootAvailable && privileges.isRootAuthorized && (
                  <button
                    onClick={() => onExecuteAction(app, 'UNINSTALL_ROOT')}
                    className="px-3.5 py-2 text-xs font-medium border border-red-300 dark:border-red-800 text-red-700 dark:text-red-300 rounded-xl hover:bg-red-50 dark:hover:bg-red-950/40"
                  >
                    Remove via Root
                  </button>
                )}
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
