import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import {
  ecosystemApi,
  type ApiKeyViewDto,
  type DeveloperApplicationDto,
  type WebhookEndpointDto,
} from '@/services/hireflowApi';
import { apiClient } from '@/services/apiClient';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Button } from '@/components/common/Button';
import { Badge } from '@/components/common/Badge';
import { useToast } from '@/components/common/Toast';
import {
  Code2,
  KeyRound,
  Webhook,
  ShieldCheck,
  Activity,
  BookOpen,
  Play,
  Send,
  RefreshCw,
  Copy,
  Trash2,
} from 'lucide-react';

type DevTab = 'overview' | 'apps' | 'keys' | 'oauth' | 'webhooks' | 'usage' | 'explorer';

const ALL_SCOPES = [
  'jobs:read',
  'jobs:write',
  'candidates:read',
  'candidates:write',
  'applications:read',
  'interviews:read',
  'interviews:write',
  'assessments:read',
  'reports:read',
  'workflows:read',
  'notifications:read',
];

const WEBHOOK_EVENTS = [
  'organization.created',
  'user.invited',
  'job.created',
  'job.updated',
  'candidate.registered',
  'application.submitted',
  'application.stage_changed',
  'interview.scheduled',
  'interview.completed',
  'assessment.completed',
  'subscription.updated',
];

export const DeveloperPortalPage: React.FC = () => {
  const { toast } = useToast();
  const qc = useQueryClient();
  const [tab, setTab] = useState<DevTab>('overview');

  // Profile form
  const [companyName, setCompanyName] = useState('');
  const [website, setWebsite] = useState('');
  const [bio, setBio] = useState('');

  // App form
  const [appName, setAppName] = useState('');
  const [appDesc, setAppDesc] = useState('');
  const [appType, setAppType] = useState('OAUTH');
  const [appScopes, setAppScopes] = useState<string[]>(['jobs:read', 'candidates:read']);

  // API key form
  const [keyName, setKeyName] = useState('Production Integration Key');
  const [keySandbox, setKeySandbox] = useState(true);
  const [keyScopes, setKeyScopes] = useState<string[]>(['jobs:read', 'candidates:read']);
  const [revealedKey, setRevealedKey] = useState<string | null>(null);

  // OAuth form
  const [oauthAppId, setOauthAppId] = useState<string>('');
  const [oauthClientName, setOauthClientName] = useState('');
  const [oauthRedirectUri, setOauthRedirectUri] = useState('https://app.example.com/oauth/callback');
  const [revealedSecret, setRevealedSecret] = useState<string | null>(null);

  // Webhook form
  const [whUrl, setWhUrl] = useState('');
  const [whDesc, setWhDesc] = useState('');
  const [whEvents, setWhEvents] = useState<string[]>(['job.created', 'application.submitted']);
  const [revealedWhSecret, setRevealedWhSecret] = useState<string | null>(null);
  const [selectedWebhookId, setSelectedWebhookId] = useState<number | null>(null);

  // Explorer state
  const [explorerApiKey, setExplorerApiKey] = useState('');
  const [explorerPath, setExplorerPath] = useState('/api/public/v2/jobs?page=0&size=10');
  const [explorerOutput, setExplorerOutput] = useState<string>('');
  const [explorerRunning, setExplorerRunning] = useState(false);

  const { data: profile, isError: profileMissing } = useQuery({
    queryKey: ['dev-profile'],
    queryFn: ecosystemApi.getProfile,
    retry: false,
  });

  const { data: apps = [] } = useQuery({
    queryKey: ['dev-apps'],
    queryFn: () => ecosystemApi.listApplications(),
  });

  const { data: apiKeys = [] } = useQuery({
    queryKey: ['dev-api-keys'],
    queryFn: () => ecosystemApi.listApiKeys(),
    enabled: tab === 'keys' || tab === 'overview',
  });

  const { data: oauthClients = [] } = useQuery({
    queryKey: ['dev-oauth-clients'],
    queryFn: () => ecosystemApi.listOAuthClients(),
    enabled: tab === 'oauth' || tab === 'overview',
  });

  const { data: webhooks = [] } = useQuery({
    queryKey: ['dev-webhooks'],
    queryFn: () => ecosystemApi.listWebhooks(),
    enabled: tab === 'webhooks' || tab === 'overview',
  });

  const { data: deliveries = [] } = useQuery({
    queryKey: ['dev-webhook-deliveries', selectedWebhookId],
    queryFn: () => ecosystemApi.listWebhookDeliveries(selectedWebhookId!),
    enabled: !!selectedWebhookId && tab === 'webhooks',
  });

  const { data: usage } = useQuery({
    queryKey: ['dev-api-usage'],
    queryFn: () => ecosystemApi.getApiUsage(),
    enabled: tab === 'usage' || tab === 'overview',
  });

  const { data: openApiSpec } = useQuery({
    queryKey: ['public-openapi-spec'],
    queryFn: ecosystemApi.getPublicOpenApiSpec,
    enabled: tab === 'explorer',
  });

  const saveProfileMut = useMutation({
    mutationFn: () => ecosystemApi.saveProfile({ companyName, website, bio }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['dev-profile'] });
      toast({ title: 'Developer profile saved', type: 'success' });
    },
    onError: (err: unknown) => toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Failed to save profile', type: 'error' }),
  });

  const createAppMut = useMutation({
    mutationFn: () => ecosystemApi.createApplication({ name: appName, description: appDesc, appType, scopes: appScopes }),
    onSuccess: () => {
      setAppName('');
      setAppDesc('');
      qc.invalidateQueries({ queryKey: ['dev-apps'] });
      toast({ title: 'Application created in DRAFT state', type: 'success' });
    },
    onError: (err: unknown) => toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Failed to create application', type: 'error' }),
  });

  const submitAppMut = useMutation({
    mutationFn: (id: number) => ecosystemApi.submitApplication(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['dev-apps'] });
      toast({ title: 'Submitted for Marketplace Admin review', type: 'success' });
    },
  });

  const createKeyMut = useMutation({
    mutationFn: () => ecosystemApi.createApiKey({ name: keyName, scopes: keyScopes, sandbox: keySandbox }),
    onSuccess: (created: ApiKeyViewDto) => {
      setRevealedKey(created.plaintextKeyOnce || null);
      qc.invalidateQueries({ queryKey: ['dev-api-keys'] });
      toast({ title: 'API key issued — copy it now', type: 'success' });
    },
    onError: (err: unknown) => toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Failed to create key', type: 'error' }),
  });

  const revokeKeyMut = useMutation({
    mutationFn: (id: number) => ecosystemApi.revokeApiKey(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['dev-api-keys'] });
      toast({ title: 'API key revoked', type: 'info' });
    },
  });

  const createOAuthMut = useMutation({
    mutationFn: () =>
      ecosystemApi.createOAuthClient({
        developerAppId: Number(oauthAppId || apps[0]?.id),
        clientName: oauthClientName || 'HireFlow OAuth App',
        redirectUris: [oauthRedirectUri],
        allowedScopes: appScopes,
        pkceRequired: true,
      }),
    onSuccess: (res) => {
      setRevealedSecret(`${res.clientId} :: ${res.plaintextSecretOnce}`);
      qc.invalidateQueries({ queryKey: ['dev-oauth-clients'] });
      toast({ title: 'OAuth 2.0 client registered', type: 'success' });
    },
    onError: (err: unknown) => toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Failed to register OAuth client', type: 'error' }),
  });

  const createWebhookMut = useMutation({
    mutationFn: () => ecosystemApi.createWebhook({ url: whUrl, events: whEvents, description: whDesc }),
    onSuccess: (res: WebhookEndpointDto) => {
      setRevealedWhSecret(res.signingSecretOnce || null);
      setWhUrl('');
      setWhDesc('');
      qc.invalidateQueries({ queryKey: ['dev-webhooks'] });
      toast({ title: 'Webhook endpoint registered', type: 'success' });
    },
    onError: (err: unknown) => toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Webhook registration blocked (check HTTPS & SSRF rules)', type: 'error' }),
  });

  const testWebhookMut = useMutation({
    mutationFn: (id: number) => ecosystemApi.testWebhook(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['dev-webhook-deliveries', selectedWebhookId] });
      qc.invalidateQueries({ queryKey: ['dev-webhooks'] });
      toast({ title: 'Test webhook delivery completed', type: 'info' });
    },
  });

  const replayMut = useMutation({
    mutationFn: (deliveryId: number) => ecosystemApi.replayWebhookDelivery(deliveryId),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['dev-webhook-deliveries', selectedWebhookId] });
      toast({ title: 'Webhook delivery replayed', type: 'info' });
    },
  });

  const runExplorer = async () => {
    if (!explorerApiKey.trim()) {
      toast({ title: 'Enter an X-API-Key (from the API Keys tab) first', type: 'error' });
      return;
    }
    setExplorerRunning(true);
    try {
      const baseRoot = (apiClient.defaults.baseURL || '').replace(/\/api\/v1\/?$/, '');
      const res = await fetch(`${baseRoot}${explorerPath}`, {
        headers: { 'X-API-Key': explorerApiKey.trim(), 'Content-Type': 'application/json' },
      });
      const json = await res.json();
      setExplorerOutput(JSON.stringify({ status: res.status, apiVersion: res.headers.get('X-API-Version'), body: json }, null, 2));
      qc.invalidateQueries({ queryKey: ['dev-api-usage'] });
    } catch (e) {
      setExplorerOutput(String(e));
    } finally {
      setExplorerRunning(false);
    }
  };

  const toggleItem = (list: string[], setList: (v: string[]) => void, item: string) => {
    setList(list.includes(item) ? list.filter((x) => x !== item) : [...list, item]);
  };

  const tabs: Array<{ id: DevTab; label: string; icon: React.ComponentType<{ className?: string }> }> = [
    { id: 'overview', label: 'Dashboard & Profile', icon: Code2 },
    { id: 'apps', label: 'Applications', icon: ShieldCheck },
    { id: 'keys', label: 'API Keys', icon: KeyRound },
    { id: 'oauth', label: 'OAuth 2.0 Apps', icon: ShieldCheck },
    { id: 'webhooks', label: 'Webhooks', icon: Webhook },
    { id: 'usage', label: 'API Usage', icon: Activity },
    { id: 'explorer', label: 'API Docs & Explorer', icon: BookOpen },
  ];

  return (
    <div className="space-y-6 bg-[#FFFFFF] text-[#0F172A]">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-[#0F172A]">Developer Portal</h1>
          <p className="text-sm text-[#64748B] mt-1">
            Build integrations using HireFlow Public API v2, OAuth 2.0 PKCE, scoped API keys, and SSRF-hardened webhooks.
          </p>
        </div>
        <Badge variant="primary">API v2 (2026-12)</Badge>
      </div>

      <div className="flex flex-wrap gap-2 border-b border-[#E2E8F0] pb-3">
        {tabs.map((t) => {
          const Icon = t.icon;
          const active = tab === t.id;
          return (
            <button
              key={t.id}
              onClick={() => setTab(t.id)}
              className={`inline-flex items-center gap-2 rounded-xl px-3.5 py-2 text-xs font-medium transition-colors cursor-pointer ${
                active ? 'bg-[#2563EB] text-white' : 'bg-[#F8FAFC] text-[#64748B] hover:text-[#0F172A] border border-[#E2E8F0]'
              }`}
            >
              <Icon className="h-3.5 w-3.5" />
              {t.label}
            </button>
          );
        })}
      </div>

      {tab === 'overview' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div className="lg:col-span-2 grid grid-cols-2 sm:grid-cols-4 gap-4">
            <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">Applications</p><p className="text-2xl font-bold mt-1">{apps.length}</p></CardContent></Card>
            <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">Active API Keys</p><p className="text-2xl font-bold mt-1">{apiKeys.filter((k) => !k.revoked).length}</p></CardContent></Card>
            <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">OAuth Clients</p><p className="text-2xl font-bold mt-1">{oauthClients.length}</p></CardContent></Card>
            <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">API Requests</p><p className="text-2xl font-bold mt-1">{usage?.totalRequests ?? 0}</p></CardContent></Card>

            <Card className="col-span-2 sm:col-span-4">
              <CardHeader><h2 className="text-sm font-semibold">Developer Sandbox &amp; Quickstart</h2></CardHeader>
              <CardContent className="space-y-3 text-sm text-[#64748B]">
                <p>1. Register your Developer Profile and create an application in <strong className="text-[#0F172A]">Applications</strong>.</p>
                <p>2. Issue a scoped sandbox key (<code className="px-1.5 py-0.5 rounded bg-[#F8FAFC] border border-[#E2E8F0]">hf_sbx_...</code>) or OAuth 2.0 client with PKCE <code className="px-1.5 py-0.5 rounded bg-[#F8FAFC] border border-[#E2E8F0]">S256</code>.</p>
                <p>3. Test live requests in <strong className="text-[#0F172A]">API Docs &amp; Explorer</strong> or connect official SDKs in <code className="px-1.5 py-0.5 rounded bg-[#F8FAFC] border border-[#E2E8F0]">sdks/</code>.</p>
              </CardContent>
            </Card>
          </div>

          <Card>
            <CardHeader>
              <h2 className="text-sm font-semibold">{profileMissing ? 'Register Developer Account' : 'Developer Profile'}</h2>
              {profile && <Badge variant="success">{profile.status}</Badge>}
            </CardHeader>
            <CardContent className="space-y-3">
              {profile && (
                <div className="rounded-xl bg-[#F8FAFC] border border-[#E2E8F0] p-3 text-xs space-y-1">
                  <p><span className="text-[#64748B]">Contact:</span> {profile.contactEmail}</p>
                  <p><span className="text-[#64748B]">Company:</span> {profile.companyName || 'Not set'}</p>
                  <p><span className="text-[#64748B]">Sandbox:</span> {profile.sandboxEnabled ? 'Enabled' : 'Disabled'}</p>
                </div>
              )}
              <input
                value={companyName}
                onChange={(e) => setCompanyName(e.target.value)}
                placeholder="Company / Organization name"
                className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm"
              />
              <input
                value={website}
                onChange={(e) => setWebsite(e.target.value)}
                placeholder="https://developers.yourcompany.com"
                className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm"
              />
              <textarea
                value={bio}
                onChange={(e) => setBio(e.target.value)}
                placeholder="Describe your recruitment integration..."
                rows={3}
                className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm"
              />
              <Button onClick={() => saveProfileMut.mutate()} disabled={saveProfileMut.isPending} className="w-full">
                {profileMissing ? 'Register Developer Profile' : 'Update Profile'}
              </Button>
            </CardContent>
          </Card>
        </div>
      )}

      {tab === 'apps' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Register Application</h2></CardHeader>
            <CardContent className="space-y-3">
              <input value={appName} onChange={(e) => setAppName(e.target.value)} placeholder="Application name" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <select value={appType} onChange={(e) => setAppType(e.target.value)} className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm bg-white">
                <option value="OAUTH">OAuth 2.0 Application</option>
                <option value="API">Server-to-Server API App</option>
                <option value="MARKETPLACE">Marketplace Integration</option>
              </select>
              <textarea value={appDesc} onChange={(e) => setAppDesc(e.target.value)} placeholder="Application description" rows={2} className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <div>
                <p className="text-xs font-medium text-[#64748B] mb-1.5">Requested Scopes</p>
                <div className="flex flex-wrap gap-1.5">
                  {ALL_SCOPES.map((s) => (
                    <button
                      key={s}
                      type="button"
                      onClick={() => toggleItem(appScopes, setAppScopes, s)}
                      className={`px-2 py-1 rounded-lg text-[11px] border cursor-pointer ${
                        appScopes.includes(s) ? 'bg-blue-50 text-[#2563EB] border-blue-200 font-medium' : 'bg-[#F8FAFC] text-[#64748B] border-[#E2E8F0]'
                      }`}
                    >
                      {s}
                    </button>
                  ))}
                </div>
              </div>
              <Button onClick={() => createAppMut.mutate()} disabled={!appName.trim() || createAppMut.isPending} className="w-full">
                Create Draft Application
              </Button>
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader><h2 className="text-sm font-semibold">Application Lifecycle</h2></CardHeader>
            <CardContent className="space-y-3">
              {apps.length === 0 ? (
                <p className="text-sm text-[#64748B]">No applications registered yet.</p>
              ) : (
                apps.map((app: DeveloperApplicationDto) => (
                  <div key={app.id} className="rounded-xl border border-[#E2E8F0] p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 bg-[#F8FAFC]">
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-sm">{app.name}</span>
                        <Badge variant={app.status === 'APPROVED' ? 'success' : app.status === 'SUSPENDED' || app.status === 'REJECTED' ? 'error' : 'primary'}>
                          {app.status}
                        </Badge>
                        <Badge variant="outline">{app.appType}</Badge>
                      </div>
                      <p className="text-xs text-[#64748B] mt-1">Scopes: {app.scopes}</p>
                      {app.reviewNotes && <p className="text-xs text-[#64748B] mt-0.5">Review: {app.reviewNotes}</p>}
                    </div>
                    <div className="flex items-center gap-2">
                      {(app.status === 'DRAFT' || app.status === 'REJECTED') && (
                        <Button size="sm" onClick={() => submitAppMut.mutate(app.id)}>
                          <Send className="h-3.5 w-3.5" /> Submit Review
                        </Button>
                      )}
                    </div>
                  </div>
                ))
              )}
            </CardContent>
          </Card>
        </div>
      )}

      {tab === 'keys' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Issue Scoped API Key</h2></CardHeader>
            <CardContent className="space-y-3">
              <input value={keyName} onChange={(e) => setKeyName(e.target.value)} placeholder="Key label" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <label className="flex items-center gap-2 text-xs text-[#0F172A]">
                <input type="checkbox" checked={keySandbox} onChange={(e) => setKeySandbox(e.target.checked)} />
                Sandbox credential (<code>hf_sbx_</code>)
              </label>
              <div className="flex flex-wrap gap-1.5">
                {ALL_SCOPES.map((s) => (
                  <button
                    key={s}
                    type="button"
                    onClick={() => toggleItem(keyScopes, setKeyScopes, s)}
                    className={`px-2 py-1 rounded-lg text-[11px] border cursor-pointer ${
                      keyScopes.includes(s) ? 'bg-blue-50 text-[#2563EB] border-blue-200 font-medium' : 'bg-[#F8FAFC] text-[#64748B] border-[#E2E8F0]'
                    }`}
                  >
                    {s}
                  </button>
                ))}
              </div>
              <Button onClick={() => createKeyMut.mutate()} disabled={createKeyMut.isPending} className="w-full">
                Generate Scoped API Key
              </Button>
              {revealedKey && (
                <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs space-y-1">
                  <p className="font-semibold text-amber-900">Copy key now (shown once):</p>
                  <code className="block break-all text-amber-950">{revealedKey}</code>
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      navigator.clipboard?.writeText(revealedKey);
                      setExplorerApiKey(revealedKey);
                      toast({ title: 'Copied & loaded into API Explorer', type: 'info' });
                    }}
                  >
                    <Copy className="h-3 w-3" /> Copy &amp; Use in Explorer
                  </Button>
                </div>
              )}
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader><h2 className="text-sm font-semibold">Issued API Keys (SHA-256 Hashed at Rest)</h2></CardHeader>
            <CardContent className="space-y-2.5">
              {apiKeys.map((k) => (
                <div key={k.id} className="rounded-xl border border-[#E2E8F0] p-3.5 flex items-center justify-between bg-[#F8FAFC]">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-semibold text-sm">{k.name}</span>
                      <code className="text-xs bg-white border border-[#E2E8F0] px-1.5 py-0.5 rounded">{k.keyPrefix}...</code>
                      <Badge variant={k.revoked ? 'error' : 'success'}>{k.revoked ? 'REVOKED' : 'ACTIVE'}</Badge>
                    </div>
                    <p className="text-xs text-[#64748B] mt-1">Scopes: {k.scopes} • Rate limit: {k.rateLimitPerMinute}/min</p>
                  </div>
                  {!k.revoked && (
                    <Button size="sm" variant="danger" onClick={() => revokeKeyMut.mutate(k.id)}>
                      <Trash2 className="h-3.5 w-3.5" /> Revoke
                    </Button>
                  )}
                </div>
              ))}
            </CardContent>
          </Card>
        </div>
      )}

      {tab === 'oauth' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Register OAuth 2.0 Client</h2></CardHeader>
            <CardContent className="space-y-3">
              <select value={oauthAppId} onChange={(e) => setOauthAppId(e.target.value)} className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm bg-white">
                <option value="">Select developer app...</option>
                {apps.map((a) => <option key={a.id} value={a.id}>{a.name} ({a.status})</option>)}
              </select>
              <input value={oauthClientName} onChange={(e) => setOauthClientName(e.target.value)} placeholder="OAuth client name" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <input value={oauthRedirectUri} onChange={(e) => setOauthRedirectUri(e.target.value)} placeholder="Exact HTTPS redirect URI" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <p className="text-[11px] text-[#64748B]">PKCE (S256) and exact redirect URI validation are enforced automatically.</p>
              <Button onClick={() => createOAuthMut.mutate()} disabled={apps.length === 0 || createOAuthMut.isPending} className="w-full">
                Create OAuth Client
              </Button>
              {revealedSecret && (
                <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs">
                  <p className="font-semibold text-amber-900">Client ID &amp; Secret (copy once):</p>
                  <code className="block break-all mt-1">{revealedSecret}</code>
                </div>
              )}
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader><h2 className="text-sm font-semibold">Registered OAuth 2.0 Applications</h2></CardHeader>
            <CardContent className="space-y-3">
              {oauthClients.map((c) => (
                <div key={c.id} className="rounded-xl border border-[#E2E8F0] p-4 bg-[#F8FAFC]">
                  <div className="flex items-center justify-between">
                    <span className="font-semibold text-sm">{c.clientName}</span>
                    <div className="flex gap-2">
                      <Badge variant="primary">{c.pkceRequired ? 'PKCE S256' : 'Standard'}</Badge>
                      <Badge variant={c.status === 'ACTIVE' ? 'success' : 'error'}>{c.status}</Badge>
                    </div>
                  </div>
                  <p className="text-xs text-[#64748B] mt-1">Client ID: <code>{c.clientId}</code> • Secret prefix: <code>{c.clientSecretPrefix}...</code></p>
                  <p className="text-xs text-[#64748B] mt-0.5">Redirects: {c.redirectUris.join(', ')}</p>
                  <p className="text-xs text-[#64748B] mt-0.5">Scopes: {c.allowedScopes.join(', ')}</p>
                </div>
              ))}
            </CardContent>
          </Card>
        </div>
      )}

      {tab === 'webhooks' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Register Webhook Endpoint</h2></CardHeader>
            <CardContent className="space-y-3">
              <input value={whUrl} onChange={(e) => setWhUrl(e.target.value)} placeholder="https://hooks.yourapp.com/hireflow" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <input value={whDesc} onChange={(e) => setWhDesc(e.target.value)} placeholder="Description" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <div className="flex flex-wrap gap-1.5">
                {WEBHOOK_EVENTS.map((ev) => (
                  <button
                    key={ev}
                    type="button"
                    onClick={() => toggleItem(whEvents, setWhEvents, ev)}
                    className={`px-2 py-1 rounded-lg text-[11px] border cursor-pointer ${
                      whEvents.includes(ev) ? 'bg-blue-50 text-[#2563EB] border-blue-200 font-medium' : 'bg-[#F8FAFC] text-[#64748B] border-[#E2E8F0]'
                    }`}
                  >
                    {ev}
                  </button>
                ))}
              </div>
              <Button onClick={() => createWebhookMut.mutate()} disabled={!whUrl.trim() || createWebhookMut.isPending} className="w-full">
                Register Webhook
              </Button>
              {revealedWhSecret && (
                <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs">
                  <p className="font-semibold text-amber-900">HMAC Signing Secret (copy once):</p>
                  <code className="block break-all mt-1">{revealedWhSecret}</code>
                </div>
              )}
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader><h2 className="text-sm font-semibold">Endpoints &amp; Delivery History</h2></CardHeader>
            <CardContent className="space-y-4">
              {webhooks.map((ep) => (
                <div key={ep.id} className="rounded-xl border border-[#E2E8F0] p-4 bg-[#F8FAFC] space-y-2">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-medium text-sm break-all">{ep.url}</span>
                    <div className="flex items-center gap-2">
                      <Badge variant={ep.enabled ? 'success' : 'error'}>{ep.enabled ? 'ENABLED' : 'DISABLED'}</Badge>
                      <Button size="sm" variant="outline" onClick={() => setSelectedWebhookId(ep.id)}>Deliveries</Button>
                      <Button size="sm" onClick={() => { setSelectedWebhookId(ep.id); testWebhookMut.mutate(ep.id); }}>Test Delivery</Button>
                    </div>
                  </div>
                  <p className="text-xs text-[#64748B]">Events: {ep.events.join(', ')} • Secret: {ep.secretHint} • Failures: {ep.failureCount}</p>
                </div>
              ))}
              {selectedWebhookId && (
                <div className="border-t border-[#E2E8F0] pt-3 space-y-2">
                  <h3 className="text-xs font-semibold uppercase tracking-wider text-[#64748B]">Deliveries for Endpoint #{selectedWebhookId}</h3>
                  {deliveries.map((d) => (
                    <div key={d.id} className="flex items-center justify-between rounded-lg border border-[#E2E8F0] p-2.5 text-xs">
                      <div>
                        <span className="font-medium">{d.eventType}</span> • <Badge variant={d.status === 'DELIVERED' ? 'success' : 'error'}>{d.status}</Badge>
                        {d.errorMessage && <p className="text-red-600 mt-0.5">{d.errorMessage}</p>}
                      </div>
                      <Button size="sm" variant="outline" onClick={() => replayMut.mutate(d.id)}>
                        <RefreshCw className="h-3 w-3" /> Replay
                      </Button>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </div>
      )}

      {tab === 'usage' && (
        <Card>
          <CardHeader>
            <h2 className="text-sm font-semibold">Public API Usage &amp; Error History</h2>
            <Badge variant="outline">Error Rate: {usage?.errorRatePercent ?? 0}%</Badge>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="grid grid-cols-3 gap-4">
              <div className="rounded-xl bg-[#F8FAFC] border border-[#E2E8F0] p-3"><p className="text-xs text-[#64748B]">Total Calls</p><p className="text-xl font-bold">{usage?.totalRequests ?? 0}</p></div>
              <div className="rounded-xl bg-[#F8FAFC] border border-[#E2E8F0] p-3"><p className="text-xs text-[#64748B]">Error Calls (4xx/5xx)</p><p className="text-xl font-bold">{usage?.errorRequests ?? 0}</p></div>
              <div className="rounded-xl bg-[#F8FAFC] border border-[#E2E8F0] p-3"><p className="text-xs text-[#64748B]">Error Rate</p><p className="text-xl font-bold">{usage?.errorRatePercent ?? 0}%</p></div>
            </div>
            <div className="space-y-2">
              {(usage?.recentCalls ?? []).slice(0, 15).map((r: { id: number; httpMethod: string; endpointPath: string; statusCode: number; latencyMs: number; correlationId?: string }) => (
                <div key={r.id} className="flex items-center justify-between rounded-lg border border-[#E2E8F0] px-3 py-2 text-xs">
                  <span><strong>{r.httpMethod}</strong> {r.endpointPath}</span>
                  <div className="flex items-center gap-2">
                    <Badge variant={r.statusCode < 400 ? 'success' : 'error'}>{r.statusCode}</Badge>
                    <span className="text-[#64748B]">{r.latencyMs}ms</span>
                  </div>
                </div>
              ))}
            </div>
          </CardContent>
        </Card>
      )}

      {tab === 'explorer' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Interactive API Explorer (Public API v2)</h2></CardHeader>
            <CardContent className="space-y-3">
              <input value={explorerApiKey} onChange={(e) => setExplorerApiKey(e.target.value)} placeholder="Paste X-API-Key (hf_sbx_... or hf_live_...)" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <select value={explorerPath} onChange={(e) => setExplorerPath(e.target.value)} className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm bg-white">
                <option value="/api/public/v2/organizations/current">GET /api/public/v2/organizations/current</option>
                <option value="/api/public/v2/jobs?page=0&size=10">GET /api/public/v2/jobs</option>
                <option value="/api/public/v2/candidates?page=0&size=10">GET /api/public/v2/candidates</option>
                <option value="/api/public/v2/applications?page=0&size=10">GET /api/public/v2/applications</option>
                <option value="/api/public/v2/interviews?page=0&size=10">GET /api/public/v2/interviews</option>
                <option value="/api/public/v2/assessments?page=0&size=10">GET /api/public/v2/assessments</option>
                <option value="/api/public/v2/workflows?page=0&size=10">GET /api/public/v2/workflows</option>
                <option value="/api/public/v2/reports/summary">GET /api/public/v2/reports/summary</option>
                <option value="/api/public/v2/notifications?page=0&size=10">GET /api/public/v2/notifications</option>
              </select>
              <Button onClick={runExplorer} disabled={explorerRunning}>
                <Play className="h-3.5 w-3.5" /> {explorerRunning ? 'Executing...' : 'Send Live Request'}
              </Button>
              {explorerOutput && (
                <pre className="rounded-xl bg-[#F8FAFC] border border-[#E2E8F0] p-3 text-xs overflow-x-auto max-h-80">{explorerOutput}</pre>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Live OpenAPI Reference</h2></CardHeader>
            <CardContent className="space-y-3 text-xs">
              <p className="text-[#64748B]">{openApiSpec?.deprecationPolicy}</p>
              <div className="space-y-2 max-h-96 overflow-y-auto">
                {(openApiSpec?.endpoints ?? []).map((ep: { method: string; path: string; scope: string; description: string }, idx: number) => (
                  <div key={idx} className="rounded-lg border border-[#E2E8F0] p-2.5 bg-[#F8FAFC]">
                    <div className="flex items-center justify-between">
                      <span className="font-mono font-semibold text-[#0F172A]">{ep.method} {ep.path}</span>
                      <Badge variant="outline">{ep.scope}</Badge>
                    </div>
                    <p className="text-[#64748B] mt-1">{ep.description}</p>
                  </div>
                ))}
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
};
