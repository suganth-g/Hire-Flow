import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { ecosystemApi } from '@/services/hireflowApi';
import { useAuth } from '@/context/AuthContext';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Button } from '@/components/common/Button';
import { Badge } from '@/components/common/Badge';
import { useToast } from '@/components/common/Toast';
import { ShieldAlert, CheckCircle2, Ban } from 'lucide-react';

type AdminTab = 'overview' | 'devapps' | 'partners' | 'catalog' | 'webhooks' | 'security';

export const MarketplaceAdminPage: React.FC = () => {
  const { user } = useAuth();
  const { toast } = useToast();
  const qc = useQueryClient();
  const isAdmin = user?.roles?.includes('ADMIN') ?? false;
  const [tab, setTab] = useState<AdminTab>('overview');

  const { data, isLoading } = useQuery({
    queryKey: ['marketplace-admin-dashboard'],
    queryFn: ecosystemApi.getMarketplaceAdminDashboard,
    enabled: isAdmin,
  });

  const reviewAppMut = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => ecosystemApi.reviewDevApp(id, status),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['marketplace-admin-dashboard'] });
      toast({ title: 'Developer application updated', type: 'success' });
    },
  });

  const verifyPartnerMut = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => ecosystemApi.verifyPartner(id, status),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['marketplace-admin-dashboard'] });
      toast({ title: 'Partner verification updated', type: 'success' });
    },
  });

  const reviewPartnerAppMut = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => ecosystemApi.reviewPartnerApp(id, status),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['marketplace-admin-dashboard'] });
      toast({ title: 'Partner submission reviewed', type: 'success' });
    },
  });

  const toggleCatalogMut = useMutation({
    mutationFn: ({ id, published }: { id: number; published: boolean }) => ecosystemApi.toggleCatalogVisibility(id, published),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['marketplace-admin-dashboard'] });
      toast({ title: 'Catalog visibility updated', type: 'info' });
    },
  });

  if (!isAdmin) {
    return (
      <Card>
        <CardContent className="p-8 text-center space-y-2">
          <ShieldAlert className="h-8 w-8 text-red-600 mx-auto" />
          <h2 className="text-lg font-bold text-[#0F172A]">Administrator Access Required</h2>
          <p className="text-sm text-[#64748B]">Marketplace Governance requires the platform ADMIN role.</p>
        </CardContent>
      </Card>
    );
  }

  const a = data?.analytics;

  return (
    <div className="space-y-6 bg-[#FFFFFF] text-[#0F172A]">
      <div>
        <h1 className="text-2xl font-bold text-[#0F172A]">Marketplace &amp; Ecosystem Administration</h1>
        <p className="text-sm text-[#64748B] mt-1">
          Approve developer apps, verify partners, govern Marketplace catalog publishing, and monitor API/webhook security events.
        </p>
      </div>

      <div className="flex flex-wrap gap-2 border-b border-[#E2E8F0] pb-3">
        {[
          { id: 'overview' as const, label: 'Analytics Overview' },
          { id: 'devapps' as const, label: 'Developer Apps' },
          { id: 'partners' as const, label: 'Partners & Reviews' },
          { id: 'catalog' as const, label: 'Integration Catalog' },
          { id: 'webhooks' as const, label: 'Webhook Monitoring' },
          { id: 'security' as const, label: 'Security Events' },
        ].map((t) => (
          <button
            key={t.id}
            onClick={() => setTab(t.id)}
            className={`px-3.5 py-2 rounded-xl text-xs font-medium cursor-pointer ${
              tab === t.id ? 'bg-[#2563EB] text-white' : 'bg-[#F8FAFC] text-[#64748B] border border-[#E2E8F0]'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {isLoading ? (
        <div className="p-8 text-center text-sm text-[#64748B]">Loading ecosystem telemetry...</div>
      ) : (
        <>
          {tab === 'overview' && a && (
            <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
              <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">Developer Apps</p><p className="text-2xl font-bold">{a.totalDeveloperApps}</p><p className="text-[11px] text-[#64748B]">{a.approvedApps} approved</p></CardContent></Card>
              <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">Partners</p><p className="text-2xl font-bold">{a.totalPartners}</p><p className="text-[11px] text-[#64748B]">{a.verifiedPartners} verified</p></CardContent></Card>
              <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">API Requests</p><p className="text-2xl font-bold">{a.totalApiRequests}</p><p className="text-[11px] text-[#64748B]">{a.apiErrorRatePercent}% errors</p></CardContent></Card>
              <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">Webhooks Delivered</p><p className="text-2xl font-bold">{a.deliveredWebhooks}</p><p className="text-[11px] text-[#64748B]">{a.failedOrDeadLetterWebhooks} dead-letter/blocked</p></CardContent></Card>
              <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">Active Integrations</p><p className="text-2xl font-bold">{a.activeInstallations}</p></CardContent></Card>
              <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">Published White-Labels</p><p className="text-2xl font-bold">{a.publishedWhiteLabels}</p></CardContent></Card>
              <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">Active Custom Domains</p><p className="text-2xl font-bold">{a.activeCustomDomains}</p></CardContent></Card>
              <Card><CardContent className="p-4"><p className="text-xs text-[#64748B]">Active Enterprise SSO</p><p className="text-2xl font-bold">{a.activeSsoConfigs}</p></CardContent></Card>
            </div>
          )}

          {tab === 'devapps' && (
            <Card>
              <CardHeader><h2 className="text-sm font-semibold">Developer Applications</h2></CardHeader>
              <CardContent className="space-y-3">
                {(data?.developerApplications ?? []).map((app: { id: number; name: string; status: string; appType: string; scopes: string }) => (
                  <div key={app.id} className="rounded-xl border border-[#E2E8F0] p-4 flex flex-wrap items-center justify-between gap-3 bg-[#F8FAFC]">
                    <div>
                      <div className="flex items-center gap-2"><span className="font-semibold text-sm">{app.name}</span><Badge variant="primary">{app.status}</Badge></div>
                      <p className="text-xs text-[#64748B] mt-1">{app.appType} • Scopes: {app.scopes}</p>
                    </div>
                    <div className="flex gap-2">
                      <Button size="sm" variant="success" onClick={() => reviewAppMut.mutate({ id: app.id, status: 'APPROVED' })}><CheckCircle2 className="h-3.5 w-3.5" /> Approve</Button>
                      <Button size="sm" variant="danger" onClick={() => reviewAppMut.mutate({ id: app.id, status: 'SUSPENDED' })}><Ban className="h-3.5 w-3.5" /> Suspend</Button>
                    </div>
                  </div>
                ))}
              </CardContent>
            </Card>
          )}

          {tab === 'partners' && (
            <div className="space-y-6">
              <Card>
                <CardHeader><h2 className="text-sm font-semibold">Partner Organizations</h2></CardHeader>
                <CardContent className="space-y-2.5">
                  {(data?.partnerOrganizations ?? []).map((po: { id: number; name: string; verificationStatus: string; partnerTier: string; contactEmail: string }) => (
                    <div key={po.id} className="rounded-xl border border-[#E2E8F0] p-3.5 flex items-center justify-between bg-[#F8FAFC] text-xs">
                      <div>
                        <span className="font-semibold text-sm text-[#0F172A]">{po.name}</span>
                        <Badge className="ml-2" variant={po.verificationStatus === 'VERIFIED' ? 'success' : 'warning'}>{po.verificationStatus}</Badge>
                        <p className="text-[#64748B] mt-0.5">{po.contactEmail} • {po.partnerTier}</p>
                      </div>
                      <div className="flex gap-2">
                        <Button size="sm" variant="success" onClick={() => verifyPartnerMut.mutate({ id: po.id, status: 'VERIFIED' })}>Verify</Button>
                        <Button size="sm" variant="danger" onClick={() => verifyPartnerMut.mutate({ id: po.id, status: 'SUSPENDED' })}>Suspend</Button>
                      </div>
                    </div>
                  ))}
                </CardContent>
              </Card>
              <Card>
                <CardHeader><h2 className="text-sm font-semibold">Partner Integration Submissions</h2></CardHeader>
                <CardContent className="space-y-2.5">
                  {(data?.partnerApplications ?? []).map((pa: { id: number; title: string; category: string; reviewStatus: string }) => (
                    <div key={pa.id} className="rounded-xl border border-[#E2E8F0] p-3.5 flex items-center justify-between bg-[#F8FAFC] text-xs">
                      <div>
                        <span className="font-semibold text-sm text-[#0F172A]">{pa.title}</span>
                        <Badge className="ml-2" variant="primary">{pa.reviewStatus}</Badge>
                        <p className="text-[#64748B] mt-0.5">{pa.category}</p>
                      </div>
                      <div className="flex gap-2">
                        <Button size="sm" variant="success" onClick={() => reviewPartnerAppMut.mutate({ id: pa.id, status: 'APPROVED' })}>Approve &amp; Publish</Button>
                        <Button size="sm" variant="danger" onClick={() => reviewPartnerAppMut.mutate({ id: pa.id, status: 'REJECTED' })}>Reject</Button>
                      </div>
                    </div>
                  ))}
                </CardContent>
              </Card>
            </div>
          )}

          {tab === 'catalog' && (
            <Card>
              <CardHeader><h2 className="text-sm font-semibold">Integration Catalog Publishing</h2></CardHeader>
              <CardContent className="space-y-2">
                {(data?.catalog ?? []).map((c: { id: number; name: string; category: string; published: boolean; version: string }) => (
                  <div key={c.id} className="flex items-center justify-between rounded-xl border border-[#E2E8F0] p-3 text-xs bg-[#F8FAFC]">
                    <div><span className="font-semibold text-sm">{c.name}</span> <Badge variant="outline">{c.category}</Badge> <span className="text-[#64748B]">v{c.version}</span></div>
                    <Button size="sm" variant={c.published ? 'outline' : 'primary'} onClick={() => toggleCatalogMut.mutate({ id: c.id, published: !c.published })}>
                      {c.published ? 'Unpublish' : 'Publish'}
                    </Button>
                  </div>
                ))}
              </CardContent>
            </Card>
          )}

          {tab === 'webhooks' && (
            <Card>
              <CardHeader><h2 className="text-sm font-semibold">Recent Webhook Deliveries</h2></CardHeader>
              <CardContent className="space-y-2 text-xs">
                {(data?.recentWebhookDeliveries ?? []).slice(0, 25).map((d: { id: number; eventType: string; status: string; organizationId: number; errorMessage?: string }) => (
                  <div key={d.id} className="flex items-center justify-between rounded-lg border border-[#E2E8F0] p-2.5">
                    <span>Org #{d.organizationId} • <strong>{d.eventType}</strong></span>
                    <Badge variant={d.status === 'DELIVERED' ? 'success' : 'error'}>{d.status}</Badge>
                  </div>
                ))}
              </CardContent>
            </Card>
          )}

          {tab === 'security' && (
            <Card>
              <CardHeader><h2 className="text-sm font-semibold">Ecosystem Security Audit Events</h2></CardHeader>
              <CardContent className="space-y-2 text-xs">
                {(data?.securityEvents ?? []).slice(0, 30).map((e: { id: number; category: string; eventType: string; actorEmail: string; severity: string; details: string }) => (
                  <div key={e.id} className="rounded-lg border border-[#E2E8F0] p-2.5 bg-[#F8FAFC]">
                    <div className="flex items-center justify-between">
                      <span className="font-semibold">{e.category} • {e.eventType}</span>
                      <Badge variant={e.severity === 'HIGH' ? 'error' : e.severity === 'WARN' ? 'warning' : 'outline'}>{e.severity}</Badge>
                    </div>
                    <p className="text-[#64748B] mt-0.5">{e.actorEmail}: {e.details}</p>
                  </div>
                ))}
              </CardContent>
            </Card>
          )}
        </>
      )}
    </div>
  );
};
