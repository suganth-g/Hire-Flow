import React, { useEffect, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { onboardingApi, privacyApi } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import {
  ShieldCheck,
  Download,
  Trash2,
  FileCheck2,
  Database,
  History,
  AlertOctagon,
} from 'lucide-react';

export const PrivacyGovernancePage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const { data: onboarding } = useQuery({
    queryKey: ['onboarding-status'],
    queryFn: () => onboardingApi.getStatus(),
  });

  const { data: consents = [] } = useQuery({
    queryKey: ['privacy-consents'],
    queryFn: privacyApi.listConsents,
  });

  const { data: exportsList = [] } = useQuery({
    queryKey: ['privacy-exports'],
    queryFn: privacyApi.listExports,
  });

  const { data: deletions = [] } = useQuery({
    queryKey: ['privacy-deletions'],
    queryFn: privacyApi.listDeletions,
  });

  const { data: retention } = useQuery({
    queryKey: ['privacy-retention', onboarding?.organizationId],
    queryFn: () => privacyApi.getRetention(onboarding?.organizationId),
    enabled: !!onboarding?.hasOrganization,
  });

  const { data: accessHistory = [] } = useQuery({
    queryKey: ['privacy-access-history'],
    queryFn: privacyApi.getAccessHistory,
  });

  const [consentType, setConsentType] = useState('PRIVACY_POLICY');
  const [policyVersion, setPolicyVersion] = useState('2026.1');
  const [exportFormat, setExportFormat] = useState<'JSON' | 'CSV'>('JSON');

  const [confirmationPhrase, setConfirmationPhrase] = useState('');
  const [currentPassword, setCurrentPassword] = useState('');
  const [deletionReason, setDeletionReason] = useState('');

  const [candDays, setCandDays] = useState(365);
  const [recDays, setRecDays] = useState(90);
  const [auditDays, setAuditDays] = useState(2555);
  const [legalHold, setLegalHold] = useState(false);

  useEffect(() => {
    if (retention) {
      setCandDays(retention.candidateRetentionDays);
      setRecDays(retention.recordingRetentionDays);
      setAuditDays(retention.auditLogRetentionDays);
      setLegalHold(retention.legalHoldEnabled);
    }
  }, [retention]);

  const consentMutation = useMutation({
    mutationFn: (accepted: boolean) =>
      privacyApi.recordConsent({ consentType, policyVersion, accepted }),
    onSuccess: () => {
      toast({ title: 'Consent preference recorded', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['privacy-consents'] });
      queryClient.invalidateQueries({ queryKey: ['privacy-access-history'] });
    },
  });

  const exportMutation = useMutation({
    mutationFn: () => privacyApi.requestExport(exportFormat),
    onSuccess: () => {
      toast({ title: 'Data export generated securely', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['privacy-exports'] });
      queryClient.invalidateQueries({ queryKey: ['privacy-access-history'] });
    },
  });

  const deletionMutation = useMutation({
    mutationFn: () =>
      privacyApi.requestDeletion({
        confirmationPhrase,
        currentPassword,
        reason: deletionReason,
      }),
    onSuccess: () => {
      toast({ title: 'Deletion request confirmed', type: 'info' });
      setConfirmationPhrase('');
      setCurrentPassword('');
      setDeletionReason('');
      queryClient.invalidateQueries({ queryKey: ['privacy-deletions'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Verification failed';
      toast({ title: msg, type: 'error' });
    },
  });

  const executeDeletionMutation = useMutation({
    mutationFn: (id: number) => privacyApi.executeDeletion(id),
    onSuccess: () => {
      toast({ title: 'Data anonymization executed', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['privacy-deletions'] });
    },
  });

  const retentionMutation = useMutation({
    mutationFn: () =>
      privacyApi.updateRetention({
        organizationId: onboarding?.organizationId,
        candidateRetentionDays: candDays,
        recordingRetentionDays: recDays,
        auditLogRetentionDays: auditDays,
        legalHoldEnabled: legalHold,
      }),
    onSuccess: () => {
      toast({ title: 'Organization retention policy saved', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['privacy-retention'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Only org admins can update retention';
      toast({ title: msg, type: 'error' });
    },
  });

  return (
    <div className="space-y-6">
      <div className="flex items-start gap-3">
        <div className="p-2.5 rounded-xl bg-blue-50 text-blue-600 mt-0.5">
          <ShieldCheck className="w-5 h-5" />
        </div>
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Privacy, Compliance &amp; Data Governance</h1>
          <p className="text-sm text-slate-500 mt-1">
            Manage policy consents, GDPR data exports, verified account deletion requests, and organization retention rules
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Consent Management */}
        <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
          <div className="flex items-center gap-2 font-semibold text-slate-900">
            <FileCheck2 className="w-5 h-5 text-blue-600" />
            <h2>Consent Management</h2>
          </div>
          <div className="flex flex-wrap gap-2">
            <select
              value={consentType}
              onChange={(e) => setConsentType(e.target.value)}
              className="flex-1 px-3 py-2 rounded-xl border border-slate-300 text-sm"
            >
              <option value="PRIVACY_POLICY">Privacy Policy</option>
              <option value="TERMS">Terms of Service</option>
              <option value="DATA_PROCESSING">Data Processing Agreement</option>
              <option value="INTERVIEW_RECORDING">Interview Recording Consent</option>
              <option value="AI_ASSISTANCE">AI Decision-Support Assistance</option>
            </select>
            <input
              type="text"
              value={policyVersion}
              onChange={(e) => setPolicyVersion(e.target.value)}
              className="w-24 px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
          </div>
          <div className="flex gap-2">
            <button
              onClick={() => consentMutation.mutate(true)}
              className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
            >
              Accept Policy
            </button>
            <button
              onClick={() => consentMutation.mutate(false)}
              className="px-4 py-2 rounded-xl border border-slate-200 hover:bg-slate-50 text-slate-700 text-xs font-semibold cursor-pointer"
            >
              Withdraw Consent
            </button>
          </div>
          <div className="space-y-1.5 max-h-40 overflow-y-auto pt-2 border-t border-slate-100">
            {consents.length === 0 ? (
              <p className="text-xs text-slate-500">No consent events recorded yet.</p>
            ) : (
              consents.map((c: { id: number; consentType: string; policyVersion: string; accepted: boolean; createdAt: string }) => (
                <div key={c.id} className="flex items-center justify-between text-xs p-2 rounded-lg bg-slate-50">
                  <span className="font-medium text-slate-900">
                    {c.consentType} (v{c.policyVersion})
                  </span>
                  <span className={c.accepted ? 'text-emerald-700 font-semibold' : 'text-red-600 font-semibold'}>
                    {c.accepted ? 'ACCEPTED' : 'WITHDRAWN'}
                  </span>
                </div>
              ))
            )}
          </div>
        </div>

        {/* Data Export */}
        <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
          <div className="flex items-center gap-2 font-semibold text-slate-900">
            <Download className="w-5 h-5 text-blue-600" />
            <h2>Personal Data Export</h2>
          </div>
          <p className="text-xs text-slate-500">
            Generate and download a portable copy of your profile, consent history, and activity records.
          </p>
          <div className="flex items-center gap-2">
            <select
              value={exportFormat}
              onChange={(e) => setExportFormat(e.target.value as 'JSON' | 'CSV')}
              className="px-3 py-2 rounded-xl border border-slate-300 text-sm"
            >
              <option value="JSON">JSON Archive</option>
              <option value="CSV">CSV Summary</option>
            </select>
            <button
              onClick={() => exportMutation.mutate()}
              disabled={exportMutation.isPending}
              className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
            >
              Generate Data Export
            </button>
          </div>
          <div className="space-y-2 max-h-40 overflow-y-auto pt-2 border-t border-slate-100">
            {exportsList.length === 0 ? (
              <p className="text-xs text-slate-500">No exports generated yet.</p>
            ) : (
              exportsList.map((ex: { id: number; exportFormat: string; status: string; createdAt: string }) => (
                <div key={ex.id} className="flex items-center justify-between p-2.5 rounded-xl bg-slate-50 text-xs">
                  <div>
                    <span className="font-semibold text-slate-900">Export #{ex.id} ({ex.exportFormat})</span>
                    <p className="text-slate-500">{new Date(ex.createdAt).toLocaleString()}</p>
                  </div>
                  <button
                    onClick={() => privacyApi.downloadExport(ex.id)}
                    className="px-3 py-1 rounded-lg bg-white border border-slate-200 hover:bg-slate-100 text-blue-600 font-semibold flex items-center gap-1 cursor-pointer"
                  >
                    <Download className="w-3.5 h-3.5" /> Download
                  </button>
                </div>
              ))
            )}
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Account Deletion */}
        <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
          <div className="flex items-center gap-2 font-semibold text-slate-900">
            <Trash2 className="w-5 h-5 text-red-600" />
            <h2>Account Deletion Request</h2>
          </div>
          <div className="p-3 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-800 flex items-start gap-2">
            <AlertOctagon className="w-4 h-4 shrink-0 mt-0.5" />
            <span>
              Deletion disables login and anonymizes personal identifiers. Statutory invoices and audit trail records are retained under legal retention rules.
            </span>
          </div>
          <div className="space-y-3">
            <input
              type="text"
              placeholder="Type: DELETE MY ACCOUNT"
              value={confirmationPhrase}
              onChange={(e) => setConfirmationPhrase(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
            <input
              type="password"
              placeholder="Confirm Current Password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
            <input
              type="text"
              placeholder="Reason (optional)"
              value={deletionReason}
              onChange={(e) => setDeletionReason(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
            <button
              onClick={() => deletionMutation.mutate()}
              disabled={confirmationPhrase.trim().toUpperCase() !== 'DELETE MY ACCOUNT' || !currentPassword}
              className="px-4 py-2 rounded-xl bg-red-600 hover:bg-red-700 disabled:opacity-50 text-white text-xs font-semibold cursor-pointer"
            >
              Submit Verified Deletion Request
            </button>
          </div>
          {deletions.length > 0 && (
            <div className="space-y-2 pt-2 border-t border-slate-100">
              {deletions.map((d: { id: number; status: string; legalRetentionNote?: string }) => (
                <div key={d.id} className="p-3 rounded-xl bg-slate-50 text-xs space-y-1">
                  <div className="flex items-center justify-between">
                    <span className="font-semibold text-slate-900">Request #{d.id} • {d.status}</span>
                    {d.status === 'CONFIRMED' && (
                      <button
                        onClick={() => executeDeletionMutation.mutate(d.id)}
                        className="px-2.5 py-1 rounded-lg bg-red-600 text-white font-semibold cursor-pointer"
                      >
                        Execute Anonymization
                      </button>
                    )}
                  </div>
                  {d.legalRetentionNote && <p className="text-slate-500">{d.legalRetentionNote}</p>}
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Retention Policy & Audit History */}
        <div className="space-y-6">
          {onboarding?.hasOrganization && (
            <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
              <div className="flex items-center gap-2 font-semibold text-slate-900">
                <Database className="w-5 h-5 text-blue-600" />
                <h2>Organization Data Retention Settings</h2>
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
                <div>
                  <label className="block text-slate-600 mb-1">Candidates (days ≥30)</label>
                  <input
                    type="number"
                    min={30}
                    value={candDays}
                    onChange={(e) => setCandDays(Number(e.target.value))}
                    className="w-full px-3 py-2 rounded-xl border border-slate-300"
                  />
                </div>
                <div>
                  <label className="block text-slate-600 mb-1">Recordings (days ≥7)</label>
                  <input
                    type="number"
                    min={7}
                    value={recDays}
                    onChange={(e) => setRecDays(Number(e.target.value))}
                    className="w-full px-3 py-2 rounded-xl border border-slate-300"
                  />
                </div>
                <div>
                  <label className="block text-slate-600 mb-1">Audit Logs (days ≥365)</label>
                  <input
                    type="number"
                    min={365}
                    value={auditDays}
                    onChange={(e) => setAuditDays(Number(e.target.value))}
                    className="w-full px-3 py-2 rounded-xl border border-slate-300"
                  />
                </div>
              </div>
              <label className="flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={legalHold}
                  onChange={(e) => setLegalHold(e.target.checked)}
                />
                Enable Legal Hold (preserves records regardless of schedule)
              </label>
              <button
                onClick={() => retentionMutation.mutate()}
                className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
              >
                Save Retention Policy
              </button>
            </div>
          )}

          <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-3">
            <div className="flex items-center gap-2 font-semibold text-slate-900">
              <History className="w-5 h-5 text-blue-600" />
              <h2>Data Access Audit Trail</h2>
            </div>
            <div className="space-y-2 max-h-52 overflow-y-auto">
              {accessHistory.length === 0 ? (
                <p className="text-xs text-slate-500">No access trail entries recorded yet.</p>
              ) : (
                accessHistory.map((item: { id: number; action: string; resourceType: string; actorEmail: string; createdAt: string }) => (
                  <div key={item.id} className="flex items-center justify-between text-xs p-2 rounded-lg bg-slate-50">
                    <div>
                      <span className="font-semibold text-slate-900">{item.action}</span>
                      <p className="text-slate-500">{item.actorEmail} • {item.resourceType}</p>
                    </div>
                    <span className="text-slate-400">{new Date(item.createdAt).toLocaleDateString()}</span>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
