import { AlertTriangle, Lock, ShieldCheck, X } from 'lucide-react';
import { AppRecord, PrivilegeState, SafetyEvaluation } from '../types/android';
import { simulateThirteenStepFallback } from '../utils/safetyEngine';

interface BulkSafetyReviewModalProps {
  items: Array<{ app: AppRecord; safety: SafetyEvaluation }>;
  privileges: PrivilegeState;
  onCancel: () => void;
  onConfirmExecute: () => void;
}

const ACTION_LABELS: Record<string, string> = {
  UNINSTALL_NORMAL: 'Standard Uninstall',
  UNINSTALL_ADB_USER: 'ADB Profile Removal',
  DISABLE: 'Disable App',
  SUSPEND_PACKAGE: 'Suspend App',
  LAUNCHER_HIDE: 'Hide in Launcher',
  BLOCKED_PROTECTED: 'Protected (Skipped)',
  MARKED_RESTRICTED: 'Restricted (No Action)',
};

export function BulkSafetyReviewModal({
  items,
  privileges,
  onCancel,
  onConfirmExecute,
}: BulkSafetyReviewModalProps) {
  if (items.length === 0) return null;

  return (
    <div
      className="fixed inset-0 z-50 bg-[#1E2538]/40 dark:bg-black/60 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="bulk-review-title"
    >
      <div className="w-full max-w-2xl max-h-[88vh] overflow-y-auto bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl shadow-xl">
        <div className="px-6 py-4 border-b border-[#E8ECF4] dark:border-[#283148] flex items-center justify-between gap-4">
          <div>
            <h3 id="bulk-review-title" className="text-base font-semibold text-[#1E2538] dark:text-slate-100">
              Safety Check Review ({items.length} selected)
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
              Each app is checked individually before taking action. Essential system apps are automatically skipped.
            </p>
          </div>
          <button
            onClick={onCancel}
            aria-label="Cancel bulk review"
            className="p-2 rounded-lg text-slate-500 hover:bg-slate-100 dark:hover:bg-[#1E2538]"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="divide-y divide-slate-100 dark:divide-[#283148]">
          {items.map(({ app, safety }) => {
            const sim = simulateThirteenStepFallback(app, safety, privileges);
            return (
              <div key={app.packageName} className="px-6 py-4 space-y-1.5">
                <div className="flex items-center justify-between gap-3">
                  <div className="font-medium text-sm text-[#1E2538] dark:text-slate-100">
                    {app.appName}
                  </div>
                  <div className="inline-flex items-center gap-1.5 text-xs font-medium">
                    {safety.riskLevel === 'RED_PROTECTED' ? (
                      <>
                        <Lock className="w-3.5 h-3.5 text-red-600 dark:text-red-400" />
                        <span className="text-red-700 dark:text-red-400">Protected</span>
                      </>
                    ) : safety.riskLevel === 'YELLOW_CAUTION' ? (
                      <>
                        <AlertTriangle className="w-3.5 h-3.5 text-amber-600 dark:text-amber-400" />
                        <span className="text-amber-700 dark:text-amber-400">Caution</span>
                      </>
                    ) : (
                      <>
                        <ShieldCheck className="w-3.5 h-3.5 text-emerald-600 dark:text-emerald-400" />
                        <span className="text-emerald-700 dark:text-emerald-400">Safe Candidate</span>
                      </>
                    )}
                  </div>
                </div>
                <div className="text-xs font-mono text-slate-500 dark:text-slate-400">
                  {app.packageName} · Planned action: {ACTION_LABELS[sim.finalAction] ?? sim.finalAction}
                </div>
                <p className="text-xs text-slate-600 dark:text-slate-300">{sim.summary}</p>
              </div>
            );
          })}
        </div>

        <div className="px-6 py-4 border-t border-[#E8ECF4] dark:border-[#283148] flex items-center justify-end gap-3 bg-[#F5F6FA]/70 dark:bg-[#0F131F]">
          <button
            onClick={onCancel}
            className="px-4 py-2 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl text-slate-700 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-[#1E2538]"
          >
            Cancel
          </button>
          <button
            onClick={onConfirmExecute}
            className="px-5 py-2 text-xs font-medium bg-[#EC1D64] hover:bg-[#D41758] text-white rounded-full transition-colors"
          >
            Confirm &amp; Verify Operations
          </button>
        </div>
      </div>
    </div>
  );
}
