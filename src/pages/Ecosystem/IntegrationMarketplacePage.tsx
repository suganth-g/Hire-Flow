import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { ecosystemApi, type MarketplaceCatalogDto } from '@/services/hireflowApi';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Button } from '@/components/common/Button';
import { Badge } from '@/components/common/Badge';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { Blocks, CheckCircle2, AlertTriangle, Unplug, Play } from 'lucide-react';

const CATEGORIES = [
  'ALL',
  'PRODUCTIVITY',
  'COMMUNICATION',
  'CALENDAR',
  'IDENTITY_AND_SSO',
  'HRMS',
  'APPLICANT_TRACKING',
  'CODING_PLATFORMS',
  'DEVELOPER_TOOLS',
  'STORAGE',
  'ANALYTICS',
];

export const IntegrationMarketplacePage: React.FC = () => {
  const { toast } = useToast();
  const qc = useQueryClient();
  const [category, setCategory] = useState('ALL');
  const [configuring, setConfiguring] = useState<MarketplaceCatalogDto | null>(null);
  const [endpointUrl, setEndpointUrl] = useState('');
  const [credentialToken, setCredentialToken] = useState('');
  const [verifyNow, setVerifyNow] = useState(true);

  const [wfEvent, setWfEvent] = useState('APPLICATION_SUBMITTED');
  const [wfSummary, setWfSummary] = useState('');

  const { data: items = [], isLoading } = useQuery({
    queryKey: ['marketplace-catalog', category],
    queryFn: () => ecosystemApi.listMarketplace(category === 'ALL' ? undefined : category),
  });

  const installMut = useMutation({
    mutationFn: () =>
      ecosystemApi.installIntegration({
        integrationKey: configuring!.integrationKey,
        endpointUrl: endpointUrl || undefined,
        credentialToken: credentialToken || undefined,
        verifyNow,
      }),
    onSuccess: (res) => {
      setConfiguring(null);
      setEndpointUrl('');
      setCredentialToken('');
      qc.invalidateQueries({ queryKey: ['marketplace-catalog'] });
      toast({
        title: `Saved (${res.connectionStatus})`,
        description: res.lastError || 'Integration configured with encrypted credentials.',
        type: res.connectionStatus === 'CONNECTED' ? 'success' : 'info',
      });
    },
    onError: (err: unknown) =>
      toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Configuration failed', type: 'error' }),
  });

  const disconnectMut = useMutation({
    mutationFn: (key: string) => ecosystemApi.disconnectIntegration(key),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['marketplace-catalog'] });
      toast({ title: 'Integration disconnected', type: 'info' });
    },
  });

  const triggerMut = useMutation({
    mutationFn: (integrationKey: string) =>
      ecosystemApi.triggerIntegrationWorkflow({ integrationKey, eventType: wfEvent, payloadSummary: wfSummary }),
    onSuccess: (res) => toast({ title: `Workflow ${res.status}`, description: res.resultMessage, type: 'success' }),
    onError: (err: unknown) =>
      toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Workflow blocked', type: 'error' }),
  });

  const statusVariant = (status: string) => {
    if (status === 'CONNECTED') return 'success';
    if (status === 'ERROR') return 'error';
    if (status === 'PENDING_VERIFICATION') return 'warning';
    return 'outline';
  };

  return (
    <div className="space-y-6 bg-[#FFFFFF] text-[#0F172A]">
      <div>
        <h1 className="text-2xl font-bold text-[#0F172A]">Integration Marketplace</h1>
        <p className="text-sm text-[#64748B] mt-1">
          Connect enterprise productivity, calendar, communication, SSO, HRMS, and developer tools using verified organization credentials.
        </p>
      </div>

      <div className="flex flex-wrap gap-1.5">
        {CATEGORIES.map((c) => (
          <button
            key={c}
            onClick={() => setCategory(c)}
            className={`px-3 py-1.5 rounded-xl text-xs font-medium border cursor-pointer ${
              category === c ? 'bg-[#2563EB] text-white border-[#2563EB]' : 'bg-[#F8FAFC] text-[#64748B] border-[#E2E8F0] hover:text-[#0F172A]'
            }`}
          >
            {c.replace(/_/g, ' ')}
          </button>
        ))}
      </div>

      {isLoading ? (
        <div className="p-8 text-center text-sm text-[#64748B]">Loading integrations...</div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
          {items.map((item) => (
            <Card key={item.id} className="flex flex-col">
              <CardHeader>
                <div className="flex items-center gap-2.5">
                  <div className="h-9 w-9 rounded-xl bg-blue-50 border border-blue-100 flex items-center justify-center text-[#2563EB]">
                    <Blocks className="h-4 w-4" />
                  </div>
                  <div>
                    <h2 className="text-sm font-semibold">{item.name}</h2>
                    <p className="text-[11px] text-[#64748B]">{item.category.replace(/_/g, ' ')} • {item.authType}</p>
                  </div>
                </div>
                <Badge variant={statusVariant(item.connectionStatus)}>{item.connectionStatus}</Badge>
              </CardHeader>
              <CardContent className="flex-1 flex flex-col justify-between space-y-4">
                <div className="space-y-2.5">
                  <p className="text-xs text-[#64748B]">{item.description}</p>
                  <div className="flex flex-wrap gap-1">
                    {item.supportedFeatures.map((f) => (
                      <Badge key={f} variant="default">{f}</Badge>
                    ))}
                  </div>
                  <p className="text-[11px] text-[#64748B]">Scopes: {item.requiredScopes.join(', ')}</p>
                  {item.lastError && (
                    <div className="flex items-start gap-1.5 rounded-lg bg-red-50 border border-red-200 p-2 text-[11px] text-red-700">
                      <AlertTriangle className="h-3.5 w-3.5 shrink-0 mt-0.5" />
                      <span>{item.lastError}</span>
                    </div>
                  )}
                  {item.connectionStatus === 'CONNECTED' && (
                    <div className="flex items-center gap-1.5 text-[11px] text-emerald-700">
                      <CheckCircle2 className="h-3.5 w-3.5" />
                      <span>Verified {item.lastVerifiedAt ? new Date(item.lastVerifiedAt).toLocaleDateString() : ''}</span>
                    </div>
                  )}
                </div>

                <div className="flex items-center gap-2 pt-2 border-t border-[#E2E8F0]">
                  <Button size="sm" onClick={() => setConfiguring(item)} className="flex-1">
                    {item.installed ? 'Configure' : 'Install & Configure'}
                  </Button>
                  {item.connectionStatus === 'CONNECTED' && (
                    <Button size="sm" variant="outline" onClick={() => triggerMut.mutate(item.integrationKey)} title="Trigger workflow">
                      <Play className="h-3.5 w-3.5" />
                    </Button>
                  )}
                  {item.installed && (
                    <Button size="sm" variant="danger" onClick={() => disconnectMut.mutate(item.integrationKey)} title="Disconnect">
                      <Unplug className="h-3.5 w-3.5" />
                    </Button>
                  )}
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      <Card>
        <CardHeader><h2 className="text-sm font-semibold">Integration Workflow Trigger Settings</h2></CardHeader>
        <CardContent className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <select value={wfEvent} onChange={(e) => setWfEvent(e.target.value)} className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm bg-white">
            <option value="APPLICATION_SUBMITTED">New Candidate Application</option>
            <option value="INTERVIEW_SCHEDULED">Interview Scheduled</option>
            <option value="STAGE_CHANGED">Candidate Stage Changed</option>
            <option value="ASSESSMENT_COMPLETED">Assessment Completed</option>
            <option value="SUBSCRIPTION_UPDATED">Subscription Updated</option>
          </select>
          <input value={wfSummary} onChange={(e) => setWfSummary(e.target.value)} placeholder="Workflow summary note (uses CONNECTED integration)" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
        </CardContent>
      </Card>

      <Modal
        open={!!configuring}
        onClose={() => setConfiguring(null)}
        title={configuring ? `Configure ${configuring.name}` : 'Configure Integration'}
        description={configuring?.setupInstructions}
      >
        <div className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-[#0F172A] mb-1">Provider HTTPS Webhook / Verification URL</label>
            <input
              value={endpointUrl}
              onChange={(e) => setEndpointUrl(e.target.value)}
              placeholder="https://hooks.slack.com/services/..."
              className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-[#0F172A] mb-1">Client Secret / Token (AES-256-GCM Encrypted)</label>
            <input
              type="password"
              value={credentialToken}
              onChange={(e) => setCredentialToken(e.target.value)}
              placeholder="Optional secret token"
              className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm"
            />
          </div>
          <label className="flex items-center gap-2 text-xs text-[#64748B]">
            <input type="checkbox" checked={verifyNow} onChange={(e) => setVerifyNow(e.target.checked)} />
            Run live connectivity verification before marking CONNECTED
          </label>
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={() => setConfiguring(null)}>Cancel</Button>
            <Button onClick={() => installMut.mutate()} disabled={installMut.isPending}>
              Save &amp; Verify
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};
